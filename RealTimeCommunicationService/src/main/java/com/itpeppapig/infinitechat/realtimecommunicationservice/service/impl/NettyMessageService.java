package com.itpeppapig.infinitechat.realtimecommunicationservice.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.json.JSONUtil;
import com.itpeppapig.infinitechat.realtimecommunicationservice.constants.MessageRcvTypeEnum;
import com.itpeppapig.infinitechat.realtimecommunicationservice.constants.PushTypeEnum;
import com.itpeppapig.infinitechat.realtimecommunicationservice.data.PushMoment.FriendApplicationNotification;
import com.itpeppapig.infinitechat.realtimecommunicationservice.data.PushMoment.NewGroupSessionNotification;
import com.itpeppapig.infinitechat.realtimecommunicationservice.data.PushMoment.NewSessionNotification;
import com.itpeppapig.infinitechat.realtimecommunicationservice.data.PushMoment.PushMomentRequest;
import com.itpeppapig.infinitechat.realtimecommunicationservice.data.ReceiveMessage.ReceiveMessageRequest;
import com.itpeppapig.infinitechat.realtimecommunicationservice.excption.ServiceException;
import com.itpeppapig.infinitechat.realtimecommunicationservice.model.*;
import com.itpeppapig.infinitechat.realtimecommunicationservice.websocket.ChannelManager;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class NettyMessageService {
    public int sendPush(PushTypeEnum pushType, Object data, String receiveUserUuid) {
        if (pushType == null || data == null || receiveUserUuid == null) {
            log.error("推送消息的类型、数据或接收用户UUID为空！");
            throw new ServiceException("用户" + receiveUserUuid + "的通道不可用或不活跃，推送消息失败。");
        }

        MessageDTO messageDTO = new MessageDTO();
        messageDTO.setType(pushType.getCode());
        messageDTO.setData(data);

        // 同一个用户可能有多个在线端（多个标签页 / 手机+电脑），全部下发
        List<Channel> channels = ChannelManager.getChannelsByUserId(receiveUserUuid);
        if (channels.isEmpty()) {
            log.info("用户 {} 当前没有活跃连接，跳过推送", receiveUserUuid);
            return 0;
        }

        String text = JSONUtil.toJsonStr(messageDTO);
        for (Channel channel : channels) {
            // 每条连接用独立 frame，Netty 的 ByteBuf 不能被重复 write
            TextWebSocketFrame frame = new TextWebSocketFrame(text);
            channel.writeAndFlush(frame).addListener((ChannelFutureListener) future -> {
                if (!future.isSuccess()) {
                    log.error("消息发送失败: {}", future.cause());
                }
            });
        }
        log.info("已下发到 {} 个在线端，内容: {}", channels.size(), text);
        return channels.size();
    }

    /**
     * 把消息推给接收者的实时连接。
     * <p>
     * 原来这里是个只有 TEXT_MESSAGE / PICTURE_MESSAGE 两个分支的 switch，
     * 红包（type=5）、文件、视频、表情落进来会**静默什么都不做**，
     * 接口却仍然返回成功，调用方以为推送成功，消息就这样丢了。
     * 现在改为先按类型构造消息体，再统一遍历推送；未单独建模的类型用通用 Message 兜住。
     */
    public int sendMessageToUser(ReceiveMessageRequest message){
        MessageRcvTypeEnum msgType = message.getType() == null ? null : MessageRcvTypeEnum.fromCode(message.getType());
        if (msgType == null) {
            log.warn("消息类型为空，无法推送，messageId={}", message.getMessageId());
            return 0;
        }

        Message payload;
        switch (msgType){
            case TEXT_MESSAGE: {
                TextMessage textMessage = new TextMessage();
                BeanUtils.copyProperties(message, textMessage);
                textMessage.setBody(BeanUtil.toBean(message.getBody(), TextMessageBody.class));
                payload = textMessage;
                break;
            }
            case PICTURE_MESSAGE: {
                PictureMessage pictureMessage = new PictureMessage();
                BeanUtils.copyProperties(message, pictureMessage);
                pictureMessage.setBody(BeanUtil.toBean(message.getBody(), PictureMessageBody.class));
                payload = pictureMessage;
                break;
            }
            case RED_PACKET_MESSAGE: {
                RedPacketMessage redPacketMessage = new RedPacketMessage();
                BeanUtils.copyProperties(message, redPacketMessage);
                redPacketMessage.setBody(BeanUtil.toBean(message.getBody(), RedPacketMessageBody.class));
                payload = redPacketMessage;
                break;
            }
            case FILE_MESSAGE:
            case VIDEO_MESSAGE:
            case EMOTICON_MESSAGE: {
                // 这几种消息服务目前没用到，先原样透传，避免以后接入时又被 switch 吃掉
                Message generic = new Message();
                BeanUtils.copyProperties(message, generic);
                generic.setBody(message.getBody());
                payload = generic;
                break;
            }
            default: {
                log.warn("未处理的消息类型：{}，messageId={}", msgType, message.getMessageId());
                return 0;
            }
        }

        List<Long> receiveUserIds = payload.getReceiveUserIds();
        if (receiveUserIds == null || receiveUserIds.isEmpty()) {
            log.warn("推送消息的接收者为空，messageId={}", payload.getMessageId());
            return 0;
        }
        log.info("待推送消息：{}", payload);
        // 接收者列表只用于路由，不必回传给客户端
        payload.setReceiveUserIds(null);

        int pushed = 0;
        for (Long receiveUser : receiveUserIds) {
            // 一个接收者可能有多端在线，sendPush 内部会遍历他的所有连接并返回下发数
            pushed += sendPush(PushTypeEnum.MESSAGE_NOTIFICATION, payload, receiveUser.toString());
        }
        log.info("本次推送完成，成功下发 {} 个连接，messageId={}", pushed, payload.getMessageId());
        return pushed;
    }

    public void sendNoticeMoment(PushMomentRequest request) {
        List<Long> userIds = request.getReceiveUserIds();
        for (Long userId : userIds) {
            if (ChannelManager.getChannelByUserId(userId.toString()) != null) {
                request.setReceiveUserIds(null);
                sendPush(PushTypeEnum.MOMENT_NOTIFICATION, request, userId.toString());
            }
        }
    }

    public void sendFriendApplicationNotification(FriendApplicationNotification notification, String userId) {
        sendPush(PushTypeEnum.FRIEND_APPLICATION_NOTIFICATION, notification, userId);
    }

    public void sendNewSessionNotification(NewSessionNotification notification, String userId) {
        sendPush(PushTypeEnum.NEW_SESSION_NOTIFICATION, notification, userId);
    }

    public void sendNewGroupSessionNotification(NewGroupSessionNotification notification, String userId) {
        sendPush(PushTypeEnum.NEW_SESSION_NOTIFICATION, notification, userId);
    }
}