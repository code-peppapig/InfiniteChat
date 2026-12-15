package com.itpeppapig.infinitechat.contactservice.constants;

import com.itpeppapig.infinitechat.contactservice.utils.SecretUtil;

public enum ConfigEnum {
    MEDIA_TYPE("application/json; charset=utf-8"),
    WORKED_ID("1"),
    DATACENTER_ID("1"),
    // 群会话默认头像。原先写死的是原作者服务器的地址，本地访问必然 404，
    // 现在指向本地 MinIO 的公开桶，可通过 GROUP_AVATAR_URL 环境变量覆盖。
    GROUP_AVATAR_URL(SecretUtil.get("GROUP_AVATAR_URL", "http://localhost:9100/infinite-chat/IM_GROUP.jpg")),
    REQUEST_SUCCESSFUL("请求成功"),
    OPTION_FAILURE("操作失败");


    private final String value;

    ConfigEnum(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }
}
