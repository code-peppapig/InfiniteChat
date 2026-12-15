package com.itpeppapig.infinitechat.authenticationservice.data.user.login;


import lombok.Data;
import lombok.experimental.Accessors;
import org.hibernate.validator.constraints.Length;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotEmpty;

@Data
@Accessors(chain = true)
public class LoginRequest {

    /**
     * 手机号（与 email 二选一，保留原字段名以兼容旧前端）
     */
    private String phone;

    /**
     * 邮箱（与 phone 二选一）
     */
    @Email(message = "邮箱格式不正确")
    private String email;

    /**
     * 密码
     */
    @NotEmpty(message = "密码不能为空")
    @Length(min = 6, max = 16, message = "密码长度在 6-16 位之间")
    private String password;

}
