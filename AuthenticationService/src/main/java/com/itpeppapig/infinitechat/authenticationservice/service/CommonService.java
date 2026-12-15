package com.itpeppapig.infinitechat.authenticationservice.service;

import com.itpeppapig.infinitechat.authenticationservice.data.common.UploadUrl.UploadUrlRequest;
import com.itpeppapig.infinitechat.authenticationservice.data.common.UploadUrl.UploadUrlResponse;

public interface CommonService {

    void sendMail(String targetEmail);

    /**
     * 发送邮箱验证码：真实投递邮件，验证码只存在 Redis，不返回给调用方。
     *
     * @param email 目标邮箱
     */
    void sendEmailCode(String email);

    /**
     * 判断邮件通道是否已配置（前端可据此决定是否展示「邮箱验证码」）。
     */
    boolean isMailEnabled();

    /**
     * 发送短信验证码。本地没有接真实通道，验证码只写 Redis + 日志。
     *
     * @return 生成的 6 位验证码（便于本地自测）
     */
    String sendSmsCode(String phone);

    UploadUrlResponse uploadUrl(UploadUrlRequest request) throws Exception;

}
