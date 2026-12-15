package com.itpeppapig.infinitechat.realtimecommunicationservice.websocket;

import cn.hutool.json.JSONUtil;
import com.itpeppapig.infinitechat.realtimecommunicationservice.constants.MessageTypeEnum;
import com.itpeppapig.infinitechat.realtimecommunicationservice.constants.UserConstants;
import com.itpeppapig.infinitechat.realtimecommunicationservice.excption.MessageTypeException;
import com.itpeppapig.infinitechat.realtimecommunicationservice.model.AckData;
import com.itpeppapig.infinitechat.realtimecommunicationservice.model.LogOutData;
import com.itpeppapig.infinitechat.realtimecommunicationservice.model.MessageDTO;
import com.itpeppapig.infinitechat.realtimecommunicationservice.utils.JwtUtil;
import io.jsonwebtoken.Claims;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler.Sharable;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.timeout.IdleStateEvent;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.net.InetAddress;


@Slf4j
@Sharable
@AllArgsConstructor
public class MessageInboundHandler extends SimpleChannelInboundHandler<TextWebSocketFrame> {

    private StringRedisTemplate redisTemplate;

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, TextWebSocketFrame msg) throws Exception {
        log.info("服务端收到了消息：{}", msg.text());

        MessageDTO messageDTO = JSONUtil.toBean(msg.text(), MessageDTO.class);
        // ACK
        // HEART_BEAT
        // LOG_OUT

        Integer type = messageDTO.getType();
        if (type == null) {
            log.warn("收到的消息没有 type 字段，已忽略：{}", msg.text());
            return;
        }

        MessageTypeEnum messageType = MessageTypeEnum.of(type);
        // 注意：这里是 switch 而不是 if-else，必须每个分支都 break/return，
        // 否则会一路 fall-through 到 default 抛 MessageTypeException，
        // 对外表现就是「连上后收到第一条心跳就被服务端断开」
        switch (messageType){
            case ACK:
                processACK(messageDTO);
                break;
            case LOG_OUT:
                processLogOut(ctx, messageDTO);
                break;
            case HEART_BEAT:
                processHeartBeat(ctx, messageDTO);
                break;
            default:
                // 未知类型只记日志，不要因为一条脏数据就断开连接
                log.warn("忽略无法识别的消息类型：{}", type);
                break;
        }
    }

    private void processACK(MessageDTO msg){
        // 处理客户端成功返回的数据
        AckData ackData = JSONUtil.toBean(msg.getData().toString(), AckData.class);
        log.info("ackData:{}",ackData);
        log.info("推送消息成功！");
    }

    private void processLogOut(ChannelHandlerContext ctx, MessageDTO msg){
        LogOutData logOutData = JSONUtil.toBean(msg.getData().toString(), LogOutData.class);
        Integer userUuid = logOutData.getUserUuid();
        log.info("请求断开用户{}的连接...",userUuid);
        offline(ctx);
        log.info("断开连接成功！");
    }

    private void processHeartBeat(ChannelHandlerContext ctx, MessageDTO msg){
        log.info("收到心跳包");
        MessageDTO messageDTO = new MessageDTO();
        messageDTO.setType(MessageTypeEnum.HEART_BEAT.getCode());
        TextWebSocketFrame frame = new TextWebSocketFrame(JSONUtil.toJsonStr(messageDTO));
        ctx.channel().writeAndFlush(frame);
    }

    private void processIllegal(MessageDTO msg){
        throw new MessageTypeException("不支持的消息格式！");
    }


    // 管道打开时调用
    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        log.info("websocket has build");
    }

    // 当管道关闭时调用
    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        offline(ctx);

        super.channelInactive(ctx);
    }


    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        // 处理心跳
        if (evt instanceof IdleStateEvent){
            IdleStateEvent event = (IdleStateEvent) evt;

            switch (event.state()){
                case READER_IDLE:
                    log.error("读空闲超时，关闭连接...{}, 用户ID{}",ctx.channel().remoteAddress(), ChannelManager.getUserByChannel(ctx.channel()));
                    offline(ctx);
                    break;
                case WRITER_IDLE:
                    log.error("写空闲超时");
                case ALL_IDLE:
                    log.error("读写空闲超时");
            }
        }
        // 处理握手，协议升级

        if (evt instanceof WebSocketServerProtocolHandler.HandshakeComplete){
            String token = NettyUtils.getAttr(ctx.channel(), NettyUtils.TOKEN);
            String userUuid = NettyUtils.getAttr(ctx.channel(), NettyUtils.UID);

            // 对 token 进行校验，不通过则直接进行关闭
            if (!validateToken(userUuid, token)){
                log.info("token invalid");
                ctx.close();
                return;
            }

            // 将登录信息放入到 redis，用户与 netty 服务器的映射
            redisTemplate.opsForValue().set(UserConstants.USER_SESSION + userUuid, InetAddress.getLocalHost().getHostAddress());

            // 允许多端同时在线：不再关闭同账号的旧连接。
            // 一旦在这里踢旧连接，两个窗口就会互相踢、又各自自动重连，
            // 形成死循环，界面表现成「已连接 / 未连接」反复闪。
            ChannelManager.addUserChannel(userUuid, ctx.channel());
            ChannelManager.addChannelUser(userUuid, ctx.channel());
            log.info("客户连接成功， 用户ID：{}，管道地址：{}，该用户在线端数：{}",
                    userUuid, ctx.channel().remoteAddress(), ChannelManager.getConnectionCount(userUuid));
        }

    }

    // 下线函数
    public void offline(ChannelHandlerContext ctx){
        String userUuid = ChannelManager.getUserByChannel(ctx.channel());
        try{
            ChannelManager.removeChannelUser(ctx.channel());
            if (userUuid != null){
                // 只摘掉这条连接，该用户其它在线端保持不动
                ChannelManager.removeUserChannel(userUuid, ctx.channel());
                log.info("客户端关闭连接UserId：{}，客户端地址：{}，该用户剩余在线端数：{}",
                        userUuid, ctx.channel().remoteAddress(), ChannelManager.getConnectionCount(userUuid));
            }
        }catch (Exception e){
            log.error("处理退出登录异常", e);
        }finally {
            // 关闭通道
            if (ctx.channel() != null){
                ctx.channel().close();
            }
            // 只有该用户已经没有任何在线端了，才删掉 Redis 里的在线登记；
            // 否则另一个端还在线，消息服务会误判「已下线」而不做实时推送
            if (userUuid != null && ChannelManager.getConnectionCount(userUuid) == 0) {
                redisTemplate.opsForValue().getAndDelete(UserConstants.USER_SESSION + userUuid);
            }
        }
    }

    private boolean validateToken(String userUuid, String token){

//        return true;
        Claims claims = JwtUtil.parse(token);
        String userId = claims.getSubject();

        // 校验不通过则直接返回 false
        return userId != null && userId.equals(userUuid);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause){
        log.error("捕获到异常：", cause);

        try {
            offline(ctx);
        }catch (Exception e){
            log.error("关闭管道失败", e);
        }
    }
}