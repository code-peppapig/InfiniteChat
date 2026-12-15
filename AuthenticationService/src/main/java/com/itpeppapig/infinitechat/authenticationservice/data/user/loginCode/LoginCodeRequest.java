package com.itpeppapig.infinitechat.authenticationservice.data.user.loginCode;

import lombok.Data;
import lombok.experimental.Accessors;
import org.hibernate.validator.constraints.Length;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.Size;

@Data
@Accessors(chain = true)
public class LoginCodeRequest {

    /**
     * 手机号：前端验证码登录走的是手机号，所以 email/phone 二选一
     */
    private String phone;

    /**
     * 邮箱（兼容旧调用方）
     */
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱长度不能超过100个字符")
    private String email;

    /**
     * 验证码
     */
    @NotEmpty(message = "验证码不能为空")
    @Length(min = 6, max = 6, message = "验证码长度为6")
    private String code;

}
