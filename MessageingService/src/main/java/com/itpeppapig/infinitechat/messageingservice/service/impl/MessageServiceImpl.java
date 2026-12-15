package com.itpeppapig.infinitechat.messageingservice.service.impl;

import cn.hutool.core.lang.Snowflake;
import cn.hutool.core.util.IdUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.itpeppapig.infinitechat.messageingservice.common.ServiceException;
import com.itpeppapig.infinitechat.messageingservice.constants.ConfigEnum;
import com.itpeppapig.infinitechat.messageingservice.constants.SessionType;
import com.itpeppapig.infinitechat.messageingservice.constants.UserConstants;
import com.itpeppapig.infinitechat.messageingservice.data.sendMsg.AppMessage;
import com.itpeppapig.infinitechat.messageingservice.data.sendMsg.KafkaMsgVO;
import com.itpeppapig.infinitechat.messageingservice.data.sendMsg.SendMsgRequest;
import com.itpeppapig.infinitechat.messageingservice.data.sendMsg.SendMsgResponse;
import com.itpeppapig.infinitechat.messageingservice.mapper.FriendMapper;
import com.itpeppapig.infinitechat.messageingservice.mapper.MessageMapper;
import com.itpeppapig.infinitechat.messageingservice.mapper.UserSessionMapper;
import com.itpeppapig.infinitechat.messageingservice.model.Friend;
import com.itpeppapig.infinitechat.messageingservice.model.Message;
import com.itpeppapig.infinitechat.messageingservice.model.Session;
import com.itpeppapig.infinitechat.messageingservice.model.User;
import com.itpeppapig.infinitechat.messageingservice.model.UserSession;
import com.itpeppapig.infinitechat.messageingservice.model.NettyNode;
import com.itpeppapig.infinitechat.messageingservice.service.NettyNodeRouter;
import com.itpeppapig.infinitechat.messageingservice.service.MessageService;
import com.itpeppapig.infinitechat.messageingservice.service.SessionService;
import com.itpeppapig.infinitechat.messageingservice.service.UserService;
import com.itpeppapig.infinitechat.messageingservice.service.UserSessionService;
import okhttp3.*;
import org.springframework.data.redis.core.RedisTemplate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.TimeZone;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class MessageServiceImpl extends ServiceImpl<MessageMapper, Message> implements MessageService {
    private static final int CORE_POOL_SIZE = 5;
    private static final int MAX_POOL_SIZE = 10;
    private static final long KEEP_ALIVE_TIME = 60L; // 60秒
    private static final int QUEUE_CAPACITY = 100;
    // 群会话默认头像，改用 ConfigEnum.GROUP_AVATAR_URL（可由 GROUP_AVATAR_URL 环境变量覆盖）
    private static final String DEFAULT_SESSION_AVATAR = ConfigEnum.GROUP_AVATAR_URL.getValue();
    private static final String TIME_ZONE_SHANGHAI = "Asia/Shanghai";
    private static final int STATUS_ACTIVE = 1;
    // 单聊会话里双方在 user_session 的角色（与 ContactService 保持一致）
    private static final int USER_ROLE_NORMAL = 3;
    private final UserService userService;
    private final FriendMapper friendMapper;
    private final UserSessionService userSessionService;
    private final UserSessionMapper userSessionMapper;
    private final SessionService sessionService;
    private final DiscoveryClient discoveryClient;
    private final RedisTemplate<String, String> redisTemplate;
    private final NettyNodeRouter nettyNodeRouter;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final OkHttpClient httpClient = new OkHttpClient();

    private final ThreadPoolExecutor groupMessageExecutor;


    public MessageServiceImpl(UserService userService,
                              FriendMapper friendMapper,
                              UserSessionService userSessionService,
                              UserSessionMapper userSessionMapper,
                              SessionService sessionService,
                              DiscoveryClient discoveryClient, RedisTemplate<String, String> redisTemplate,
                              KafkaTemplate<String, String> kafkaTemplate,
                              NettyNodeRouter nettyNodeRouter) {
        this.userService = userService;
        this.friendMapper = friendMapper;
        this.userSessionService = userSessionService;
        this.userSessionMapper = userSessionMapper;
        this.sessionService = sessionService;
        this.discoveryClient = discoveryClient;
        this.redisTemplate = redisTemplate;
        this.kafkaTemplate = kafkaTemplate;
        this.nettyNodeRouter = nettyNodeRouter;
        this.groupMessageExecutor = new ThreadPoolExecutor(
                CORE_POOL_SIZE,
                MAX_POOL_SIZE,
                KEEP_ALIVE_TIME,
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(QUEUE_CAPACITY),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );;
    }

    @Override
    public SendMsgResponse sendMessage(SendMsgRequest request) {
        // 1. 校验用户是否真实存在
        validateSender(request.getSendUserId());
        // 2. 判断单聊还是群聊，群聊去获取用户名单，并且校验好友关系
        List<Long> receiveUserIds = getReceiveUserIds(request);
        validateReceiveUserIds(receiveUserIds);
        // 3. 构建消息
        AppMessage appMessage = buildAppMessage(request, receiveUserIds);
        Long messageId = generateMessageId();
        Date createdAt = new Date();
        appMessage.setMessageId(messageId);
        appMessage.setCreatedAt(formatDate(createdAt));
        // 单聊时前端只传 sessionId=0，落库后没法按会话把历史消息查出来。
        // 这里解析出真实的单聊会话 ID，**只写进 Kafka 消息**，
        // request 和 appMessage 保持原样 —— 实时推送和接口响应完全不变，
        // 解析失败也只退回 0，不会影响发消息。
        Long realSessionId = resolveRealSessionId(request);
        sendKafkaMessage(request, realSessionId, messageId, createdAt);

        // 4.通过redis查询接收者的netty服务在哪
        sendRealTimeMessage(request, appMessage, createdAt);

        return buildResponseMsgVo(appMessage);
    }

    /**
     * 解析单聊消息对应的真实会话 ID。
     * <p>
     * 前端单聊只传 sessionId=0（后端单聊只认 receiveUserId），消息落库后 session_id 也是 0，
     * 离线消息接口按会话查历史就再也关联不上。这里在发送时定位双方的单聊会话，
     * 查不到就补建一个。
     * <p>
     * 任何异常都吞掉并返回 null —— 解析失败最多让落库的 session_id 继续是 0（和现在一样），
     * 绝不能因为它影响消息发送。
     */
    private Long resolveRealSessionId(SendMsgRequest request) {
        if (!Objects.equals(request.getSessionType(), SessionType.SINGLE.getValue())) {
            // 群聊：前端传来的就是真实会话 ID
            return null;
        }
        try {
            return resolveSingleChatSessionId(request.getSendUserId(), request.getReceiveUserId(), true);
        } catch (Exception e) {
            log.warn("解析单聊会话失败，按原逻辑发送（sessionId 保持 {}）", request.getSessionId(), e);
            return null;
        }
    }

    /**
     * 解析（或按需创建）两个用户之间的单聊会话 ID。
     * <p>
     * 单聊时前端只传 sessionId=0，消息落库、红包都要靠这个方法定位到真正的会话。
     */
    @Override
    public Long resolveSingleChatSessionId(Long senderId, Long peerId, boolean createIfAbsent) {
        if (senderId == null || peerId == null || senderId.equals(peerId)) {
            return null;
        }

        List<Long> common = userSessionMapper.findCommonSingleChatSessionIds(senderId, peerId);
        if (common != null && !common.isEmpty()) {
            return common.get(0);
        }
        if (!createIfAbsent) {
            return null;
        }
        return createSingleSession(senderId, peerId);
    }

    /**
     * 补建一对好友的单聊会话，并登记双方的 user_session 关系。
     */
    private Long createSingleSession(Long userId, Long peerId) {
        Long sessionId = generateMessageId();

        Session session = new Session();
        session.setId(sessionId);
        session.setName("");
        session.setType(SessionType.SINGLE.getValue());
        session.setStatus(STATUS_ACTIVE);
        sessionService.save(session);

        insertUserSession(userId, sessionId);
        insertUserSession(peerId, sessionId);

        // 并发下可能建出多个会话，统一取 id 最小的（雪花 ID 递增，等价于最早创建），
        // 保证同一对好友的消息始终挂在同一个会话上
        List<Long> common = userSessionMapper.findCommonSingleChatSessionIds(userId, peerId);
        if (common != null && !common.isEmpty()) {
            return common.get(0);
        }
        return sessionId;
    }

    private void insertUserSession(Long userId, Long sessionId) {
        UserSession userSession = new UserSession();
        userSession.setId(generateMessageId());
        userSession.setUserId(userId);
        userSession.setSessionId(sessionId);
        userSession.setRole(USER_ROLE_NORMAL);
        userSession.setStatus(STATUS_ACTIVE);
        userSessionService.save(userSession);
    }

    private void sendKafkaMessage(SendMsgRequest sendMsgRequest, Long realSessionId, Long messageId, Date createdAt) {
        KafkaMsgVO kafkaMsgVO = new KafkaMsgVO();
        BeanUtils.copyProperties(sendMsgRequest, kafkaMsgVO);
        kafkaMsgVO.setMessageId(messageId);
        kafkaMsgVO.setCreateAt(createdAt);
        // 覆盖成真实的单聊会话 ID（群聊时 realSessionId 为 null，保持前端传来的值）
        if (realSessionId != null) {
            kafkaMsgVO.setSessionId(realSessionId);
        }

        String kafkaJSON = JSON.toJSONString(kafkaMsgVO);

        kafkaTemplate.send(ConfigEnum.KAFKA_TOPICS.getValue(), sendMsgRequest.getSessionId().toString(), kafkaJSON)
                .addCallback(result -> log.info("Kafka消息发送成功: {}", result.getRecordMetadata()),
                        ex -> log.error("Kafka消息发送失败: {}", ex.getMessage()));
    }

    private void sendRealTimeMessage(SendMsgRequest sendMsgRequest, AppMessage appMessage, Date createdAt) {
        String json = JSON.toJSONString(appMessage);
        String receiveUserId = String.valueOf(sendMsgRequest.getReceiveUserId());
        // 在线登记（Redis）是权威：用户当前实际连在哪台 Netty 上
        String onlineNodeIp = redisTemplate.opsForValue().get(UserConstants.USER_SESSION + receiveUserId);
        // 推送目标的完整地址：优先用在线登记；登记缺失时用一致性哈希算出归属节点兜底
        String targetUrl = null;
        if (onlineNodeIp != null && !onlineNodeIp.isEmpty()) {
            targetUrl = "http://" + onlineNodeIp + ":" + ConfigEnum.RTC_PORT.getValue();
        } else {
            NettyNode hashNode = nettyNodeRouter.locate(receiveUserId);
            if (hashNode != null) {
                targetUrl = hashNode.url();
                log.info("接收者 {} 没有在线登记，按一致性哈希兜底到节点 {}", receiveUserId, hashNode.address());
            }
        }
        RequestBody requestBody = RequestBody.create(
                MediaType.parse(ConfigEnum.MEDIA_TYPE.getValue()),
                json
        );

        List<ServiceInstance> instances = discoveryClient.getInstances("RealTimeCommunicationService");
        if (instances.isEmpty()) {
            throw new ServiceException("没有可用的RealTimeCommunicationService服务实例");
        }

        if (sendMsgRequest.getSessionType() == SessionType.SINGLE.getValue()) {
            sendSingleMessage(sendMsgRequest, requestBody, targetUrl);
        } else {
            sendGroupMessage(instances, requestBody);
        }
    }

    private void sendSingleMessage(SendMsgRequest sendMsgRequest, RequestBody requestBody, String targetUrl) {
        String receiveUserId = String.valueOf(sendMsgRequest.getReceiveUserId());
        try {
            if (targetUrl != null) {
                Request request = new Request.Builder()
                    .url(targetUrl + ConfigEnum.MSG_URL.getValue())
                        .post(requestBody)
                        .build();
                int pushedCount = executeHttpRequest(request);
                // 用户在 Redis 里登记了在线，但 netty 端一个连接都没推出去：
                // 说明对端其实没在听（闪断重连、页面刚刷新等）。以前这里悄悄当成功，
                // 消息就凭空消失了，现在至少留下明确告警。
                if (pushedCount == 0) {
                    log.warn("接收者 {} 已登记在线，但实时推送了 0 个连接（对端可能刚断开/正在重连）", receiveUserId);
                }
            } else {
                log.info("接收者已下线: {}", receiveUserId);
            }
        } catch (Exception e) {
            log.error("发送单聊消息失败: {}", e.getMessage());
            throw new ServiceException("发送单聊消息失败");
        }
    }

    /**
     * 群聊推送：广播给每一个 RTC 实例。
     * <p>
     * 原来这里 addHeader("Authorization", token)，而 token 传进来的是「发送者的 netty 地址」，
     * 群聊时该值为 null（群消息没有单一接收者，Redis 里查不到）。
     * OkHttp 对 null 的 header value 直接抛 NPE，而这行写在 try 外面，
     * 异常被线程池的 Future 吞掉 —— 结果就是群消息一条都推不出去，日志里也毫无痕迹。
     * 另外 RTC 的接收接口并不校验 Authorization，这个头本来就没必要。
     */
    private void sendGroupMessage(List<ServiceInstance> instances, RequestBody requestBody) {
        for (ServiceInstance instance : instances) {
            groupMessageExecutor.submit(() -> {
                String url = instance.getUri().toString() + ConfigEnum.MSG_URL.getValue();
                try {
                    Request request = new Request.Builder()
                            .url(url)
                            .post(requestBody)
                            .build();
                    int pushed = executeHttpRequest(request);
                    log.info("成功发送群聊消息到 {}，下发 {} 个连接", url, pushed);
                } catch (Exception e) {
                    log.error("发送群聊消息到 {} 失败: {}", url, e.getMessage(), e);
                }
            });
        }
    }

    private SendMsgResponse buildResponseMsgVo(AppMessage appMessage) {
        SendMsgResponse responseMsgVo = new SendMsgResponse();
        BeanUtils.copyProperties(appMessage, responseMsgVo);
        responseMsgVo.setSessionId(String.valueOf(appMessage.getSessionId()));
        responseMsgVo.setCreatedAt(appMessage.getCreatedAt());
        return responseMsgVo;
    }

    /**
     * 调用 netty 的推送接口。
     *
     * @return 实际推送到的连接数；响应里没有该字段时返回 -1
     */
    private int executeHttpRequest(Request request) throws IOException {
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("HTTP请求失败: " + response);
            }
            ResponseBody responseBody = response.body();
            if (responseBody != null) {
                String responseString = responseBody.string();
                // 处理响应内容（根据业务需求）
                log.info("HTTP响应: {}", responseString);
                return parsePushedCount(responseString);
            }
            return -1;
        }
    }

    private int parsePushedCount(String responseString) {
        try {
            JSONObject data = JSON.parseObject(responseString).getJSONObject("data");
            if (data == null) {
                return -1;
            }
            Integer pushedCount = data.getInteger("pushedCount");
            return pushedCount == null ? -1 : pushedCount;
        } catch (Exception e) {
            log.warn("解析推送结果失败: {}", e.getMessage());
            return -1;
        }
    }

    private void validateSender(Long sendUserId) {
        User senderUser = userService.getById(sendUserId);
        log.info("发送者状态: {}", sendUserId);
        if (senderUser == null || senderUser.getStatus() != STATUS_ACTIVE) {
            throw new ServiceException("发送者状态异常");
        }
    }

    private List<Long> getReceiveUserIds(SendMsgRequest sendMsgRequest) {
        List<Long> receiveUserIds = new ArrayList<>();
        int sessionType = sendMsgRequest.getSessionType();

        if (sessionType == SessionType.SINGLE.getValue()) {
            Long receiveUserId = sendMsgRequest.getReceiveUserId();
            receiveUserIds.add(receiveUserId);
            validateSingleSession(sendMsgRequest.getSendUserId(), receiveUserId);
        } else {
            receiveUserIds.addAll(userSessionService.getUserIdsBySessionId(sendMsgRequest.getSessionId()));
            log.info("群聊接收者列表: {}", receiveUserIds);
            boolean removed = receiveUserIds.remove(sendMsgRequest.getSendUserId());
            if (removed) {
                log.info("移除发送者后的接收者列表: {}", receiveUserIds);
            } else {
                throw new ServiceException("发送者不在群聊内");
            }
        }

        return receiveUserIds;
    }

    private void validateReceiveUserIds(List<Long> receiveUserIds) {
        if (receiveUserIds == null || receiveUserIds.isEmpty()) {
            throw new ServiceException("接收者列表不能为空");
        }
    }

    private AppMessage buildAppMessage(SendMsgRequest sendMsgRequest, List<Long> receiveUserIds) {
        AppMessage appMessage = new AppMessage();
        BeanUtils.copyProperties(sendMsgRequest, appMessage);
        appMessage.setBody(sendMsgRequest.getBody());
        appMessage.setReceiveUserIds(receiveUserIds);

        User senderUser = userService.getById(sendMsgRequest.getSendUserId());
        appMessage.setAvatar(senderUser.getAvatar());
        appMessage.setUserName(senderUser.getUserName());

        Session session = sessionService.getById(sendMsgRequest.getSessionId());

        if (appMessage.getSessionType() == SessionType.SINGLE.getValue()) {
            appMessage.setSessionAvatar(null);
            appMessage.setSessionName(null);
        } else {
            appMessage.setSessionAvatar(DEFAULT_SESSION_AVATAR);
            appMessage.setSessionName(session.getName());
        }

        log.info("AppMessage: {}", appMessage);
        return appMessage;
    }

    private Long generateMessageId() {
        Snowflake snowflake = IdUtil.getSnowflake(
                Integer.parseInt(ConfigEnum.WORKED_ID.getValue()),
                Integer.parseInt(ConfigEnum.DATACENTER_ID.getValue())
        );
        return snowflake.nextId();
    }

    private void validateSingleSession(Long sendUserId, Long receiveUserId) {
        User receiverUser = userService.getById(receiveUserId);
        if (receiverUser == null || receiverUser.getStatus() != STATUS_ACTIVE) {
            throw new ServiceException("接收者 " + receiveUserId + " 状态异常");
        }

        Friend friend = friendMapper.selectFriendship(sendUserId, receiveUserId);
        log.info("发送者ID: {}, 接收者ID: {}", sendUserId, receiveUserId);
        if (friend == null || friend.getStatus() != STATUS_ACTIVE) {
            throw new ServiceException("发送者 " + sendUserId + " 与接收者 " + receiveUserId + " 不是好友关系");
        }
    }

    private String formatDate(Date date) {
        SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        formatter.setTimeZone(TimeZone.getTimeZone(TIME_ZONE_SHANGHAI));
        return formatter.format(date);
    }
}