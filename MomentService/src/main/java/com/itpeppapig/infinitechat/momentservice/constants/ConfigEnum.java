package com.itpeppapig.infinitechat.momentservice.constants;

public enum ConfigEnum {
    // 原先这里有一组阿里云短信的 AccessKey / 模板常量，但整个工程没有任何地方引用它们，
    // 而且那是真实凭据不能入库，所以直接删掉。确实要接短信时，
    // 用环境变量（ALIYUN_SMS_ACCESS_KEY_ID 等）从配置里读，不要写回代码。
    TOKEN_SECRET_KEY("goat"),
    PASSWORD_SALT("goat"),
    WX_STATE("goat"),
    WORKED_ID("1"),
    DATACENTER_ID("1"),
    IMAGE_URI("http://localhost:9100/infinitec-chat/"),
    IMAGE_PATH("/home/img/avatar"),
    NOTICE_URL("/api/v1/message/push/moment"),
    MEDIA_TYPE("application/json; charset=utf-8"),
    MINIO_SERVER_URL("http://localhost:9100"),
    MINIO_ACCESS_KEY("minioadmin"),
    MINIO_SECRET_KEY("minioadmin"),
    REQUEST_SUCCESSFUL("请求成功"),
    MINIO_BUCKET_NAME("infinitec-chat");

    private final String value;

    ConfigEnum(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }
}
