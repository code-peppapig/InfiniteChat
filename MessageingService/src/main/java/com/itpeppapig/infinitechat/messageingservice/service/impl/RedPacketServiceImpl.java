package com.itpeppapig.infinitechat.messageingservice.service.impl;

import cn.hutool.core.lang.Snowflake;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.itpeppapig.infinitechat.messageingservice.constants.BalanceLogType;
import com.itpeppapig.infinitechat.messageingservice.constants.RedPacketStatus;
import com.itpeppapig.infinitechat.messageingservice.constants.SessionType;
import com.itpeppapig.infinitechat.messageingservice.data.senRedPackage.RedPacketMessageBody;
import com.itpeppapig.infinitechat.messageingservice.data.senRedPackage.SendRedPacketRequest;
import com.itpeppapig.infinitechat.messageingservice.data.senRedPackage.SendRedPacketResponse;
import com.itpeppapig.infinitechat.messageingservice.common.ServiceException;
import com.itpeppapig.infinitechat.messageingservice.constants.RedPacketConstants;
import com.itpeppapig.infinitechat.messageingservice.data.sendMsg.SendMsgRequest;
import com.itpeppapig.infinitechat.messageingservice.data.sendMsg.SendMsgResponse;
import com.itpeppapig.infinitechat.messageingservice.mapper.BalanceLogMapper;
import com.itpeppapig.infinitechat.messageingservice.mapper.RedPacketMapper;
import com.itpeppapig.infinitechat.messageingservice.mapper.UserBalanceMapper;
import com.itpeppapig.infinitechat.messageingservice.model.BalanceLog;
import com.itpeppapig.infinitechat.messageingservice.model.RedPacket;
import com.itpeppapig.infinitechat.messageingservice.model.UserBalance;
import com.itpeppapig.infinitechat.messageingservice.service.MessageService;
import com.itpeppapig.infinitechat.messageingservice.service.RedPacketService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 红包服务实现类，负责红包的发送和过期处理。
 */
@Slf4j
@Service
public class RedPacketServiceImpl extends ServiceImpl<RedPacketMapper, RedPacket> implements RedPacketService {
    private final UserBalanceMapper userBalanceMapper;
    private final BalanceLogMapper balanceLogMapper;
    private final MessageService messageService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final Snowflake snowflake;

    @Autowired
    public RedPacketServiceImpl(UserBalanceMapper userBalanceMapper,
                                BalanceLogMapper balanceLogMapper,
                                MessageService messageService,
                                RedisTemplate<String, Object> redisTemplate) {
        this.userBalanceMapper = userBalanceMapper;
        this.balanceLogMapper = balanceLogMapper;
        this.messageService = messageService;
        this.redisTemplate = redisTemplate;
        this.snowflake = IdUtil.getSnowflake(
                Integer.parseInt(RedPacketConstants.WORKED_ID.getValue()),
                Integer.parseInt(RedPacketConstants.DATACENTER_ID.getValue())
        );
    }

    /**
     * 发送红包
     *
     * @param request 发送红包请求
     * @return 响应消息
     * @throws ServiceException 服务异常
     */
    @Override
    @Transactional
    public SendRedPacketResponse sendRedPacket(SendRedPacketRequest request) throws ServiceException {
        // 提取并验证参数
        SendRedPacketRequest.Body body = request.getBody();
        validateSendRedPacketRequest(body);
        // 单聊红包只能设置 1 个（群聊可以设置多个）
        validateRedPacketCount(request, body);

        Long senderId = request.getSendUserId();
        BigDecimal totalAmount = body.getTotalAmount();
        int totalCount = body.getTotalCount();
        int redPacketType = body.getRedPacketType();

        // 检查发送者余额
        deductUserBalance(getUserBalance(senderId), totalAmount);

        // 单聊时前端只传 sessionId=0，这里换成真实的单聊会话 ID
        Long sessionId = resolveRedPacketSessionId(request);

        // 创建红包记录
        RedPacket redPacket = createRedPacket(senderId, sessionId, request, body, totalAmount, totalCount, redPacketType);

        // 记录余额变更日志
        createBalanceLog(senderId, totalAmount.negate(), BalanceLogType.SEND_RED_PACKET, redPacket.getRedPacketId());

        // 发送红包消息
        SendRedPacketResponse response = sendRedPacketMessage(request, redPacket);

        // 设置红包剩余个数到Redis
        setRedPacketCountToRedis(redPacket.getRedPacketId(), totalCount);

        return response;
    }

    /**
     * 处理红包过期
     *
     * @param redPacketId 红包ID
     */
    @Override
    @Transactional
    public void handleExpiredRedPacket(Long redPacketId) {
        RedPacket redPacket = getRedPacketById(redPacketId);

        if (redPacket == null || !RedPacketStatus.UNCLAIMED.equals(redPacket.getStatus())) {
            log.info("红包不存在、已被领取完或已过期，红包ID: {}", redPacketId);
            return;
        }

        BigDecimal remainingAmount = redPacket.getRemainingAmount();
        if (remainingAmount.compareTo(BigDecimal.ZERO) > 0) {
            refundRemainingAmount(redPacket);
        }
    }

    /**
     * 验证发送红包请求的参数
     *
     * @param body 请求体
     * @throws ServiceException 参数验证失败
     */
    /**
     * 红包份数校验：单聊只能设置 1 个，群聊可以设置多个。
     */
    private void validateRedPacketCount(SendRedPacketRequest request, SendRedPacketRequest.Body body) throws ServiceException {
        if (Objects.equals(request.getSessionType(), SessionType.SINGLE.getValue())
                && body.getTotalCount() != 1) {
            throw new ServiceException("单聊红包只能设置 1 个");
        }
    }

    /**
     * 取红包所属的会话 ID。单聊时前端只传 sessionId=0，
     * 这里解析成真实的单聊会话 ID，这样红包消息落库后能按会话被拉取到。
     */
    private Long resolveRedPacketSessionId(SendRedPacketRequest request) {
        if (!Objects.equals(request.getSessionType(), SessionType.SINGLE.getValue())) {
            return request.getSessionId();
        }
        try {
            Long sessionId = messageService.resolveSingleChatSessionId(
                    request.getSendUserId(), request.getReceiveUserId(), true);
            return sessionId != null ? sessionId : request.getSessionId();
        } catch (Exception e) {
            log.warn("解析单聊会话失败，红包 sessionId 保持 {}", request.getSessionId(), e);
            return request.getSessionId();
        }
    }

    private void validateSendRedPacketRequest(SendRedPacketRequest.Body body) throws ServiceException {
        if (body == null) {
            throw new ServiceException("请求体不能为空");
        }

        BigDecimal totalAmount = body.getTotalAmount();
        int totalCount = body.getTotalCount();
        int redPacketType = body.getRedPacketType();

        if (totalAmount == null || totalAmount.compareTo(RedPacketConstants.MIN_AMOUNT.getBigDecimalValue()) < 0) {
            throw new ServiceException("红包总金额不能低于0.01元");
        }

        BigDecimal maxTotalAmount = RedPacketConstants.MAX_AMOUNT_PER_PACKET.getBigDecimalValue()
                .multiply(BigDecimal.valueOf(totalCount));
        if (totalAmount.compareTo(maxTotalAmount) > 0) {
            throw new ServiceException("红包总金额超过允许的最大值");
        }

        BigDecimal minAmountPerPacket = totalAmount.divide(
                BigDecimal.valueOf(totalCount),
                RedPacketConstants.DIVIDE_SCALE.getIntValue(),
                RoundingMode.DOWN
        );
        if (minAmountPerPacket.compareTo(RedPacketConstants.MIN_AMOUNT.getBigDecimalValue()) < 0) {
            throw new ServiceException("单个红包金额不能低于0.01元");
        }
        if (minAmountPerPacket.compareTo(RedPacketConstants.MAX_AMOUNT_PER_PACKET.getBigDecimalValue()) > 0) {
            throw new ServiceException("单个红包金额不能超过200元");
        }

        if (!RedPacketConstants.RED_PACKET_TYPE_NORMAL.getIntValue().equals(redPacketType) &&
                !RedPacketConstants.RED_PACKET_TYPE_RANDOM.getIntValue().equals(redPacketType)) {
            throw new ServiceException("无效的红包类型");
        }
    }

    /**
     * 获取用户余额信息
     *
     * @param userId 用户ID
     * @return 用户余额
     * @throws ServiceException 用户余额信息不存在或余额不足
     */
    private UserBalance getUserBalance(Long userId) throws ServiceException {
        UserBalance userBalance = userBalanceMapper.selectById(userId);
        if (userBalance == null) {
            // 新注册账号还没有入账记录，视作余额 0 并补一条，
            // 这样发红包时提示的是「余额不足」而不是莫名其妙的「用户余额信息不存在」
            userBalance = new UserBalance()
                    .setUserId(userId)
                    .setBalance(BigDecimal.ZERO)
                    .setUpdatedAt(LocalDateTime.now());
            try {
                userBalanceMapper.insert(userBalance);
            } catch (DuplicateKeyException e) {
                userBalance = userBalanceMapper.selectById(userId);
            }
        }
        return userBalance;
    }

    /**
     * 扣除用户余额
     *
     * @param userBalance 用户余额
     * @param amount       扣除金额
     * @throws ServiceException 扣减余额失败
     */
    private void deductUserBalance(UserBalance userBalance, BigDecimal amount) throws ServiceException {
        BigDecimal newBalance = userBalance.getBalance().subtract(amount);
        if (newBalance.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("余额不足");
        }

        userBalance.setBalance(newBalance);
        int updateCount = userBalanceMapper.updateById(userBalance);
        if (updateCount != 1) {
            throw new ServiceException("余额扣减失败");
        }
    }

    /**
     * 创建红包记录
     *
     * @param senderId      发送者ID
     * @param request       发送红包请求
     * @param body          请求体
     * @param totalAmount   红包总金额
     * @param totalCount    红包总个数
     * @param redPacketType 红包类型
     * @return 创建的红包对象
     */
    private RedPacket createRedPacket(Long senderId, Long sessionId, SendRedPacketRequest request,
                                      SendRedPacketRequest.Body body,
                                      BigDecimal totalAmount,
                                      int totalCount,
                                      int redPacketType) {
        RedPacket redPacket = new RedPacket();
        redPacket.setRedPacketId(generateId());
        redPacket.setSenderId(senderId);
        redPacket.setSessionId(sessionId != null ? sessionId : request.getSessionId());

        // 若红包封面文案是否为空或为null则设置默认祝福语
        String text = body.getRedPacketWrapperText();
        if (text == null || text.trim().isEmpty()) {
            redPacket.setRedPacketWrapperText("恭喜发财，大吉大利");
        }else {
            redPacket.setRedPacketWrapperText(text);
        }
        redPacket.setRedPacketType(redPacketType);
        redPacket.setTotalAmount(totalAmount);
        redPacket.setTotalCount(totalCount);
        redPacket.setRemainingAmount(totalAmount);
        redPacket.setRemainingCount(totalCount);
        redPacket.setStatus(RedPacketStatus.UNCLAIMED.getStatus());
        redPacket.setCreatedAt(LocalDateTime.now());

        this.save(redPacket);
        return redPacket;
    }

    /**
     * 创建余额变更日志
     *
     * @param userId    用户ID
     * @param amount    变更金额
     * @param logType   变更类型
     * @param relatedId 关联ID（如红包ID）
     */
    private void createBalanceLog(Long userId, BigDecimal amount, BalanceLogType logType, Long relatedId) {
        BalanceLog balanceLog = new BalanceLog();
        balanceLog.setBalanceLogId(generateId());
        balanceLog.setUserId(userId);
        balanceLog.setAmount(amount);
        balanceLog.setType(logType.getType());
        balanceLog.setCreatedAt(LocalDateTime.now());
        balanceLog.setRelatedId(relatedId);
        balanceLogMapper.insert(balanceLog);
    }

    /**
     * 发送红包消息
     *
     * @param request    发送红包请求
     * @param redPacket  红包对象
     * @return 响应消息
     * @throws ServiceException 发送消息失败
     */
    private SendRedPacketResponse sendRedPacketMessage(SendRedPacketRequest request, RedPacket redPacket) throws ServiceException {
        SendMsgRequest sendMsgRequest = new SendMsgRequest();
        BeanUtils.copyProperties(request, sendMsgRequest);

        RedPacketMessageBody redPacketMessageBody = new RedPacketMessageBody();
        redPacketMessageBody.setContent(String.valueOf(redPacket.getRedPacketId()));
        redPacketMessageBody.setRedPacketWrapperText(redPacket.getRedPacketWrapperText());
        sendMsgRequest.setBody(redPacketMessageBody);

        try {
            SendMsgResponse sendMsgResponse = messageService.sendMessage(sendMsgRequest);
            SendRedPacketResponse sendRedPacketResponse = new SendRedPacketResponse();
            BeanUtils.copyProperties(sendMsgResponse, sendRedPacketResponse);
            return sendRedPacketResponse;
        } catch (Exception e) {
            log.error("发送红包消息失败，红包ID: {}", redPacket.getRedPacketId(), e);
            throw new ServiceException("发送红包消息失败");
        }
    }

    /**
     * 将红包剩余个数设置到 Redis
     *
     * @param redPacketId 红包ID
     * @param totalCount  红包总个数
     */
    private void setRedPacketCountToRedis(Long redPacketId, int totalCount) {
        String redisKey = RedPacketConstants.RED_PACKET_KEY_PREFIX.getValue() + redPacketId;
        redisTemplate.opsForValue().set(redisKey, totalCount, Duration.ofHours(RedPacketConstants.RED_PACKET_EXPIRE_HOURS.getIntValue()));
    }

    /**
     * 生成雪花ID
     *
     * @return 唯一ID
     */
    private Long generateId() {
        return snowflake.nextId();
    }

    /**
     * 获取红包记录
     *
     * @param redPacketId 红包ID
     * @return 红包对象
     */
    private RedPacket getRedPacketById(Long redPacketId) {
        return this.getById(redPacketId);
    }

    /**
     * 退还红包剩余金额并更新红包状态
     *
     * @param redPacket 红包对象
     * @throws ServiceException 退还余额失败
     */
    private void refundRemainingAmount(RedPacket redPacket) throws ServiceException {
        Long senderId = redPacket.getSenderId();
        BigDecimal remainingAmount = redPacket.getRemainingAmount();

        UserBalance userBalance = userBalanceMapper.selectById(senderId);
        if (userBalance != null) {
            userBalance.setBalance(userBalance.getBalance().add(remainingAmount));
            int updateCount = userBalanceMapper.updateById(userBalance);
            if (updateCount != 1) {
                throw new ServiceException("退还余额失败");
            }

            // 记录余额变更日志
            createBalanceLog(senderId, remainingAmount, BalanceLogType.REFUND_RED_PACKET, redPacket.getRedPacketId());
        }

        // 更新红包状态为已过期
        redPacket.setStatus(RedPacketStatus.EXPIRED.getStatus());
        this.updateById(redPacket);
    }
}