package com.itpeppapig.infinitechat.offlinedatastoreservice.constants.config;

import com.itpeppapig.infinitechat.offlinedatastoreservice.utils.SecretUtil;
import org.apache.commons.lang3.ObjectUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public enum ConfigEnum {

    WORKED_ID("WORKED_Id","1"),
    DATACENTER_ID("DATACENTER_ID","1"),
    GROUP_TYPE("GROUP_TYPE","2"),
    MESSAGE_TYPE("MESSAGE_TYPE","5"),
    // 群会话默认头像。原先写死的是原作者服务器的地址，本地访问必然 404，
    // 现在指向本地 MinIO 的公开桶，可通过 GROUP_AVATAR_URL 环境变量覆盖。
    GROUP_AVATAR("GROUP_AVATAR", SecretUtil.get("GROUP_AVATAR_URL", "http://localhost:9100/infinite-chat/IM_GROUP.jpg"));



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
