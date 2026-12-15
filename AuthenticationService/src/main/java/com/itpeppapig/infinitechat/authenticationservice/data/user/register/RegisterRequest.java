package com.itpeppapig.infinitechat.authenticationservice.data.user.register;


import lombok.Data;
import lombok.experimental.Accessors;
import org.hibernate.validator.constraints.Length;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotEmpty;

@Data
@Accessors(chain = true)
public class RegisterRequest {

    /**
     * 手机号（与 email 二选一）
     */
    private String phone;

    /**
     * 邮箱（与 phone 二选一，验证码会发到邮箱）
     */
    @Email(message = "邮箱格式不正确")
    private String email;

    @NotEmpty(message = "密码不能为空")
    @Length(min = 6, max = 16, message = "密码长度在 6-16 位之间")
    private String password;

    @NotEmpty(message = "验证码不能为空")
    @Length(min = 6, max = 6, message = "验证码长度为 6 位")
    private String code;

}
