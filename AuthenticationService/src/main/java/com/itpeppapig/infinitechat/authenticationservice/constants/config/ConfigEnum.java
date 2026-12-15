package com.itpeppapig.infinitechat.authenticationservice.constants.config;



import com.itpeppapig.infinitechat.authenticationservice.utils.SecretUtil;
import lombok.Getter;

@Getter
public enum ConfigEnum {

    // JWT 密钥：必须与 RealTimeCommunicationService/constants/ConfigEnum 的 TOKEN_SECRET_KEY 完全一致。
    // jjwt 0.9.1 的 signWith(String)/setSigningKey(String) 都会先对字符串做 Base64 解码，
    // 所以这里存的是「Base64 编码后的 64 字节密钥」，同时满足 HS512 的密钥长度要求。
    // 真实密钥不写死在代码里，改由 JWT_SECRET_KEY 环境变量（或 -D 启动参数）注入；
    // 这里的默认值是一个公开的占位密钥，只够本地开发用，上线必须覆盖。
    TOKEN_SECRET_KEY("tokenSecretKey", SecretUtil.get("JWT_SECRET_KEY",
            "SW5maW5pdGVDaGF0LVBVQkxJQy1ERVYtS0VZLWNoYW5nZS1tZS1pbi1wcm9kdWN0aW9uLTMyYnl0ZXMtcGFkMA=="));

    private final String value;

    private final String text;

    ConfigEnum(String text, String value){
        this.text = text;
        this.value = value;
    }

}
