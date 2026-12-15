package com.itpeppapig.infinitechat.realtimecommunicationservice.constants;

import com.itpeppapig.infinitechat.realtimecommunicationservice.utils.SecretUtil;
import org.apache.commons.lang3.ObjectUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public enum ConfigEnum {

    // 阿里云短信的 AccessKey 属于真实凭据，不入库，改由 ALIYUN_SMS_ACCESS_KEY_ID /
    // ALIYUN_SMS_ACCESS_KEY_SECRET 环境变量（或 -D 启动参数）注入。
    SMS_ACCESS_KEY_ID("smsAccessKeyId", SecretUtil.get("ALIYUN_SMS_ACCESS_KEY_ID", "")),
    SMS_ACCESS_KEY_SECRET("smsAccessKeySecret", SecretUtil.get("ALIYUN_SMS_ACCESS_KEY_SECRET", "")),
    SMS_SIG_NAME("smsSigName","Zzw"),
    SMS_TEMPLATE_CODE("smsTemplateCode","SMS_468395208"),
    // 必须与 AuthenticationService 的 TOKEN_SECRET_KEY 一致，否则 Netty 校验 token 必然失败。
    // 真实密钥由 JWT_SECRET_KEY 环境变量（或 -D 启动参数）注入，默认值只是公开的本地开发占位符。
    TOKEN_SECRET_KEY("tokenSecretKey", SecretUtil.get("JWT_SECRET_KEY",
            "SW5maW5pdGVDaGF0LVBVQkxJQy1ERVYtS0VZLWNoYW5nZS1tZS1pbi1wcm9kdWN0aW9uLTMyYnl0ZXMtcGFkMA==")),
    PASSWORD_SALT("passwordSalt","goat"),
    WX_STATE("wxState","goat"),
    WORKED_ID("workedId","1"),
    DATACENTER_ID("DATACENTER_ID","1"),
    IMAGE_URI("imageUri", SecretUtil.get("IMAGE_BASE_URL", "http://localhost:9100/infinite-chat/")),
    IMAGE_PATH("imagePath", "/home/img/avatar/"),
    NETTY_SERVER_HEAD("nettyServerHead","Nacos:"),
    REDIS_CONVERT_SEND("redisConvertSend","userLogout");

    private final String text;

    private final String value;

    ConfigEnum(String text, String value) {
        this.text = text;
        this.value = value;
    }


    public static List<String> getValues() {
          return Arrays.stream(ConfigEnum.values()).map(ConfigEnum::getValue).collect(Collectors.toList());
    }


    public static ConfigEnum getEnumByValue(String value) {
        if (ObjectUtils.isEmpty(value)) {
            return null;
        }
        for (ConfigEnum anEnum : ConfigEnum.values()) {
            if (anEnum.getValue().equals(value)) {
                return anEnum;
            }

        }
        return null;
    }
    public String getText() {
        return text;
    }


    public String getValue() {
        return value;
    }


}
