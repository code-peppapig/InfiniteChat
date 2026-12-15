package com.itpeppapig.infinitechat.authenticationservice.service.impl;

import com.itpeppapig.infinitechat.authenticationservice.constants.config.OSSConstant;
import com.itpeppapig.infinitechat.authenticationservice.constants.user.RegisterConstant;
import com.itpeppapig.infinitechat.authenticationservice.data.common.UploadUrl.UploadUrlRequest;
import com.itpeppapig.infinitechat.authenticationservice.data.common.UploadUrl.UploadUrlResponse;
import com.itpeppapig.infinitechat.authenticationservice.service.CommonService;
import com.itpeppapig.infinitechat.authenticationservice.utils.OSSUtil;
import com.itpeppapig.infinitechat.authenticationservice.utils.RandomNumUtil;
import com.itpeppapig.infinitechat.authenticationservice.utils.SendMailUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;


@Service
@Slf4j
public class CommonServiceImpl implements CommonService {

    /**
     * 验证码有效期（分钟）
     */
    private static final long CODE_EXPIRE_MINUTES = 5;

    /**
     * 同一账号两次发送验证码的最小间隔（秒）
     */
    private static final long CODE_SEND_INTERVAL_SECONDS = 60;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private OSSUtil ossUtil;

    @Autowired
    private SendMailUtil sendMailUtil;

    @Override
    public void sendMail(String targetEmail) {
        sendEmailCode(targetEmail);
    }

    @Override
    public void sendEmailCode(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new IllegalArgumentException("邮箱不能为空");
        }
        if (!sendMailUtil.isEnabled()) {
            // 直接报错，不要「假装发成功」——否则用户会一直等一封永远不来的邮件
            throw new IllegalStateException("邮件服务未配置：请先在 AuthenticationService 的配置里填写 mail.username 与 mail.password（SMTP 授权码）");
        }

        // 60 秒内只允许发一次：否则网关重试或用户连点会连着发几封，
        // 而 Redis 只保留最后一个验证码，用户拿第一封的码去注册反而会失败
        acquireSendPermit(email);

        String code = RandomNumUtil.getRandomNum();
        // 先写 Redis 再发信：发信慢，避免用户抢先提交验证码时查不到
        saveCode(email, code);
        try {
            sendMailUtil.sendEmailCode(email, code);
        } catch (Exception e) {
            log.error("发送验证码邮件失败，email={}，原因：{}", email, e.getMessage(), e);
            // 发送失败就把刚写的码和发送限制一起清掉，允许立刻重试
            redisTemplate.delete(RegisterConstant.REGISTER_CODE + email);
            redisTemplate.delete(RegisterConstant.CODE_SEND_LIMIT + email);
            throw new IllegalStateException("验证码邮件发送失败：" + e.getMessage());
        }
    }

    @Override
    public boolean isMailEnabled() {
        return sendMailUtil.isEnabled();
    }

    @Override
    public String sendSmsCode(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            throw new IllegalArgumentException("手机号不能为空");
        }
        acquireSendPermit(phone);

        String code = RandomNumUtil.getRandomNum();
        saveCode(phone, code);
        // 本地没接短信通道，把验证码打到日志，方便联调时直接取
        log.info("【本地验证码】phone={}, code={}", phone, code);
        return code;
    }

    /**
     * 同一个账号 60 秒内只允许发一次验证码，防止网关重试/用户连点导致重复投递。
     * 用 setIfAbsent 保证并发下也只有一个请求能拿到许可。
     */
    private void acquireSendPermit(String account) {
        String limitKey = RegisterConstant.CODE_SEND_LIMIT + account;
        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(limitKey, "1", CODE_SEND_INTERVAL_SECONDS, TimeUnit.SECONDS);
        if (!Boolean.TRUE.equals(acquired)) {
            throw new IllegalStateException("验证码发送过于频繁，请 " + CODE_SEND_INTERVAL_SECONDS + " 秒后再试");
        }
    }

    private void saveCode(String account, String code) {
        redisTemplate.opsForValue().set(
                RegisterConstant.REGISTER_CODE + account, code, CODE_EXPIRE_MINUTES, TimeUnit.MINUTES);
    }

    @Override
    public UploadUrlResponse uploadUrl(UploadUrlRequest request) throws Exception {
        String fileName = request.getFileName();

        String uploadUrl = ossUtil.uploadUrl(OSSConstant.BUCKET_NAME, fileName, OSSConstant.PICTURE_EXPIRE_TIME);
        String downUrl = ossUtil.downUrl(OSSConstant.BUCKET_NAME, fileName);
        UploadUrlResponse response = new UploadUrlResponse();
        response.setUploadUrl(uploadUrl)
                .setDownloadUrl(downUrl);

        return response;
    }
}
