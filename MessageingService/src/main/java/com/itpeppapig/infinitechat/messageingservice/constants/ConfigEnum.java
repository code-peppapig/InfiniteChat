package com.itpeppapig.infinitechat.messageingservice.constants;

import com.itpeppapig.infinitechat.messageingservice.utils.SecretUtil;
import org.apache.commons.lang3.ObjectUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public enum ConfigEnum {

    // 原先这里有一组阿里云短信的 AccessKey / 模板常量，但整个工程没有任何地方引用它们，
    // 而且那是真实凭据不能入库，所以直接删掉。确实要接短信时，
    // 用环境变量（ALIYUN_SMS_ACCESS_KEY_ID 等）从配置里读，不要写回代码。
    TOKEN_SECRET_KEY("tokenSecretKey","goat"),
    PASSWORD_SALT("passwordSalt","goat"),
    WX_STATE("wxState","goat"),
    WORKED_ID("workedId","1"),
    DATACENTER_ID("DATACENTER_ID","1"),
    IMAGE_URI("imageUri", SecretUtil.get("IMAGE_BASE_URL", "http://localhost:9100/infinite-chat/")),
    // 群会话的默认头像。原先写死的是原作者服务器的地址，本地访问必然 404，
    // 现在指向本地 MinIO 的公开桶，可通过 GROUP_AVATAR_URL 环境变量覆盖。
    GROUP_AVATAR_URL("groupAvatarUrl", SecretUtil.get("GROUP_AVATAR_URL", "http://localhost:9100/infinite-chat/IM_GROUP.jpg")),
    MEDIA_TYPE("mediaType","application/json; charset=utf-8"),
    MSG_URL("msgUrl","/api/v1/message/user/"), //RealTimeCommunicationService服务推送接口
    RTC_PORT("rtcPort", "8083"),
    KAFKA_TOPICS("kafkaTopics","thousands_word_message"),
    HTTP_CONFIG("httpConfig","application/json; charset=utf-8"),
    IMAGE_PATH("imagePath", "/home/img/avatar/");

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
