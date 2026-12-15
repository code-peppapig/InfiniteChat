package com.itpeppapig.infinitechat.authenticationservice.data.user.login;


import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class LoginResponse {

    private String userId;

    private String userName;

    /**
     * 前端 user store 用的是 nickname / username 两个字段，这里补上，避免前端取到 undefined。
     * 注意：Java 字段不能直接叫 username —— 它和 userName 只差大小写，
     * Lombok 会判定冲突从而不生成 setUsername，所以用 @JsonProperty 映射成 JSON 的 username。
     */
    private String nickname;

    @JsonProperty("username")
    private String userAccount;

    private String avatar;

    private String signature;

    private Integer gender;

    private Integer status;

    private String token;

    /**
     * 前端 login() 直接用这个地址建 WebSocket 连接（netty 服务地址）
     */
    private String nettyUrl;

}
