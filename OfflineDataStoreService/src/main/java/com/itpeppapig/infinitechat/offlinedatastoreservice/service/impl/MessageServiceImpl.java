package com.itpeppapig.infinitechat.offlinedatastoreservice.service.impl;


import cn.hutool.core.bean.BeanUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.itpeppapig.infinitechat.offlinedatastoreservice.common.TextMessage;
import com.itpeppapig.infinitechat.offlinedatastoreservice.common.TextMessageBody;
import com.itpeppapig.infinitechat.offlinedatastoreservice.constants.config.ConfigEnum;
import com.itpeppapig.infinitechat.offlinedatastoreservice.data.offlineMessage.*;
import com.itpeppapig.infinitechat.offlinedatastoreservice.mapper.MessageMapper;
import com.itpeppapig.infinitechat.offlinedatastoreservice.model.Message;
import com.itpeppapig.infinitechat.offlinedatastoreservice.model.RedPacket;
import com.itpeppapig.infinitechat.offlinedatastoreservice.model.Session;
import com.itpeppapig.infinitechat.offlinedatastoreservice.model.User;
import com.itpeppapig.infinitechat.offlinedatastoreservice.model.UserSession;
import com.itpeppapig.infinitechat.offlinedatastoreservice.service.MessageService;
import com.itpeppapig.infinitechat.offlinedatastoreservice.service.SessionService;
import com.itpeppapig.infinitechat.offlinedatastoreservice.service.UserService;
import com.itpeppapig.infinitechat.offlinedatastoreservice.service.UserSessionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;

@Service
@Slf4j
public class MessageServiceImpl extends ServiceImpl<MessageMapper, Message> implements MessageService {
    @Autowired
    private MessageMapper messageMapper;

    @Autowired
    private UserSessionService userSessionService;

    @Autowired
    private UserService userService;

    @Autowired
    private SessionService sessionService;

    @Override
    public OfflineMessageResponse getOfflineMessage(OfflineMessageRequest request) {
        Set<Long> sessionIds = userSessionService.findSessionIdByUserId(request.getUserId());

        OfflineMessageResponse offlineMessageResponse = new OfflineMessageResponse();
        List<OfflineMessage> offlineMessage = new ArrayList<>();

        // 没有聊天，直接返回
        if (sessionIds.isEmpty()){
            return offlineMessageResponse;
        }

        // 否则去获取session中的消息
        HashMap<Long, List<OfflineMessageDetail>> offlineMsgDetails = this.findOfflineMsgBySessionId(sessionIds, request.getTime());
        List<Session> sessions = sessionService.listByIds(sessionIds);

        for (Session session : sessions) {
            OfflineMessage offlineMsg = new OfflineMessage();
            offlineMsg.setSessionId(session.getId().toString());
            offlineMsg.setSessionType(session.getType());

            if (session.getType() == Integer.valueOf(ConfigEnum.GROUP_TYPE.getValue())) {
                offlineMsg.setSessionAvatar(ConfigEnum.GROUP_AVATAR.getValue());
                offlineMsg.setSessionName(session.getName());
            } else {
                // 单聊：把对端用户带出来。前端会话列表是用对方 userId 作 key 的，
                // 不知道对端是谁就没法把这个会话放到对应联系人的位置上
                Long peerId = findPeerUserId(session.getId(), request.getUserId());
                if (peerId != null) {
                    offlineMsg.setPeerUserId(String.valueOf(peerId));
                    User peer = userService.getById(peerId);
                    if (peer != null) {
                        offlineMsg.setPeerUserName(peer.getUserName());
                        offlineMsg.setPeerUserAvatar(peer.getAvatar());
                    }
                }
            }

            List<OfflineMessageDetail> offlineMessageList = offlineMsgDetails.get(session.getId());
            if (offlineMessageList!=null){
                offlineMsg.setOfflineMessageDetails(offlineMessageList);
                offlineMsg.setTotal((long) offlineMessageList.size());

                offlineMessage.add(offlineMsg);
            }

        }

        offlineMessageResponse.setOfflineMessages(offlineMessage);
        return offlineMessageResponse;

    }

    /**
     * 找出单聊会话里「不是当前用户」的那一方
     */
    private Long findPeerUserId(Long sessionId, Long currentUserId) {
        if (sessionId == null || currentUserId == null) {
            return null;
        }
        QueryWrapper<UserSession> wrapper = new QueryWrapper<>();
        wrapper.eq("session_id", sessionId).ne("user_id", currentUserId).last("limit 1");
        UserSession userSession = userSessionService.getOne(wrapper);
        return userSession == null ? null : userSession.getUserId();
    }

    public HashMap<Long, List<OfflineMessageDetail>> findOfflineMsgBySessionId(Set<Long> sessionId, String time) {
        HashMap<Long, List<OfflineMessageDetail>> messageMap = new HashMap<>();

        // 时间格式不对时按「全部历史」处理，不要让接口直接 500
        LocalDateTime dateTime;
        try {
            dateTime = LocalDateTime.parse(time, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            log.warn("离线消息查询的时间格式不合法: {}, 按全部历史处理", time);
            dateTime = LocalDateTime.of(2020, 1, 1, 0, 0, 0);
        }

        MPJLambdaWrapper<Message> wrapper = new MPJLambdaWrapper<Message>()
                .selectAll(Message.class)
                .selectAll(RedPacket.class)
                .selectAll(User.class)
                .selectAssociation(RedPacket.class, Message::getRedPacket)
                .selectAssociation(User.class, Message::getUser)
                .in("t.session_id", sessionId)
                .ge("t.created_at", dateTime)
                .leftJoin(RedPacket.class, RedPacket::getRedPacketId, Message::getContent)
                .leftJoin(User.class, User::getUserId, Message::getSenderId);

        List<Message> messages = messageMapper.selectJoinList(Message.class, wrapper);

        log.info("messages:{}", messages);
        for (Message message : messages) {
            OfflineMessageDetail offlineMsgDetail = new OfflineMessageDetail();
            OfflineMessageBody offlineMessageBody = new OfflineMessageBody();

            SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

            offlineMessageBody.setCreatedAt(formatter.format(message.getCreatedAt()));
            offlineMessageBody.setContent(message.getContent());

            if (message.getReplyId() != null) {
                offlineMessageBody.setReplyId(message.getReplyId().toString());
            }

            offlineMsgDetail.setOfflineMessageBody(offlineMessageBody);

            //如果是红包则设置红包封面文案
            // 注意：red_packet / user 都是 leftJoin 出来的，可能为 null，
            // 这里不判空的话，一条缺红包记录或缺用户的消息就能让整个接口 NPE 挂掉
            if (message.getType() != null
                    && message.getType().equals(Integer.valueOf(ConfigEnum.MESSAGE_TYPE.getValue()))
                    && message.getRedPacket() != null) {
                OfflineRedPacketMessageBody body = new OfflineRedPacketMessageBody(message.getRedPacket().getRedPacketWrapperText());
                BeanUtils.copyProperties(offlineMessageBody, body);

                offlineMsgDetail.setOfflineMessageBody(body);
            }

            // 设置发送人信息
            User sender = message.getUser();
            offlineMsgDetail.setUserName(sender == null ? "未知用户" : sender.getUserName());
            offlineMsgDetail.setAvatar(sender == null ? null : sender.getAvatar());

            // 设置消息详情信息
            offlineMsgDetail.setMessageId(message.getMessageId() == null ? null : message.getMessageId().toString());
            offlineMsgDetail.setSendUserId(message.getSenderId() == null ? null : message.getSenderId().toString());
            offlineMsgDetail.setType(message.getType());

            // 如果不存在当前 sessionId 则需要初始化
            if (!messageMap.containsKey(message.getSessionId())){
                messageMap.put(message.getSessionId(), new ArrayList<>());
            }

            messageMap.get(message.getSessionId()).add(offlineMsgDetail);
        }

        return messageMap;
    }

    public void saveOfflineMessage(String message) {
        TextMessage textMessage;
        try {
            textMessage = JSONUtil.toBean(message, TextMessage.class);
        } catch (Exception e) {
            log.warn("离线消息不是合法 JSON，跳过: {}", e.getMessage());
            return;
        }

        if (textMessage == null || textMessage.getMessageId() == null) {
            log.warn("离线消息缺少 messageId，跳过");
            return;
        }

        // 幂等：Kafka 是「至少一次」投递语义，消费者重启/重平衡时同一条消息可能被投递多次，
        // 不去重的话 message 表里会出现重复的消息。
        if (existsByMessageId(textMessage.getMessageId())) {
            log.info("离线消息 {} 已落库，跳过重复消息", textMessage.getMessageId());
            return;
        }

        Message msg = new Message();
        BeanUtil.copyProperties(textMessage, msg);

        // body 可能为空或结构不同（红包消息的 body 里没有 replyId），不能直接解引用
        TextMessageBody body = textMessage.getBody();
        if (body != null) {
            msg.setContent(body.getContent());
            msg.setReplyId(body.getReplyId());
        }
        msg.setSenderId(textMessage.getSendUserId());

        int insert = this.baseMapper.insert(msg);

        if (insert <= 0) {
            throw new RuntimeException("保存离线消息失败");
        }
    }

    /**
     * 判断该消息是否已经落库
     */
    private boolean existsByMessageId(Long messageId) {
        QueryWrapper<Message> wrapper = new QueryWrapper<>();
        wrapper.eq("message_id", messageId);
        return this.count(wrapper) > 0;
    }
}




