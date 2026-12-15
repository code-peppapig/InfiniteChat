package com.itpeppapig.infinitechat.authenticationservice.utils;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.mail.EmailException;
import org.apache.commons.mail.SimpleEmail;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 邮件发送。
 * <p>
 * 原来这里把「发件邮箱 + 授权码」硬编码成原作者的个人账号，换环境就发不出去，
 * 且授权码泄露在源码里。现在全部走配置（application.yml 的 mail.*），
 * 没配置时会明确报错，而不是打印一行堆栈就当没事发生。
 */
@Component
@Slf4j
public class SendMailUtil {

    /** 是否启用真实发信 */
    @Value("${mail.enabled:false}")
    private boolean enabled;

    @Value("${mail.smtp.host:smtp.qq.com}")
    private String host;

    @Value("${mail.smtp.port:465}")
    private int port;

    /** 465 端口用 SSL，587 一般走 STARTTLS */
    @Value("${mail.smtp.ssl:true}")
    private boolean ssl;

    @Value("${mail.username:}")
    private String username;

    /** SMTP 授权码，不是邮箱登录密码 */
    @Value("${mail.password:}")
    private String password;

    @Value("${mail.from:}")
    private String from;

    @Value("${mail.from-name:千言}")
    private String fromName;

    @Value("${mail.subject:千言 InfiniteChat 验证码}")
    private String subject;

    public boolean isEnabled() {
        return enabled
                && username != null && !username.trim().isEmpty()
                && password != null && !password.trim().isEmpty();
    }

    /**
     * 发送验证码邮件。失败时抛异常，交由上层给出明确提示。
     */
    public void sendEmailCode(String targetEmail, String authCode) throws EmailException {
        if (!isEnabled()) {
            throw new EmailException("邮件服务未配置：请在配置里填写 mail.username 与 mail.password（SMTP 授权码）");
        }
        System.setProperty("mail.smtp.ssl.protocols", "TLSv1.2");

        SimpleEmail mail = new SimpleEmail();
        mail.setHostName(host);
        mail.setSmtpPort(port);
        mail.setAuthentication(username, password);
        mail.setFrom(from == null || from.trim().isEmpty() ? username : from, fromName);
        mail.setSSLOnConnect(ssl);
        mail.addTo(targetEmail);
        mail.setSubject(subject);
        mail.setMsg("您的验证码是：" + authCode + "，5 分钟内有效。\n\n如非本人操作，请忽略本邮件。");
        mail.send();

        log.info("验证码邮件已发送至 {}", maskEmail(targetEmail));
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        int at = email.indexOf('@');
        String name = email.substring(0, at);
        String shown = name.length() <= 2 ? name.substring(0, 1) + "*" : name.substring(0, 2) + "***";
        return shown + email.substring(at);
    }
}
