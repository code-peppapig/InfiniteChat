package com.itpeppapig.infinitechat.authenticationservice.data.user.loginCode;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class LoginCodeResponse {

    private String userId;

    private String userName;

    private String nickname;

    /**
     * 见 LoginResponse 里的说明：字段名不能和 userName 只差大小写，否则 Lombok 不生成 setter
     */
    @JsonProperty("username")
    private String userAccount;

    private String avatar;

    private String signature;

    private Integer gender;

    private Integer status;

    private String token;

    /**
     * 前端登录后用它建 WebSocket 连接
     */
    private String nettyUrl;
}
