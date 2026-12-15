package com.itpeppapig.infinitechat.realtimecommunicationservice.utils;

/**
 * 敏感配置的读取入口。
 * <p>
 * 优先级：系统属性（-Dxxx=xxx） > 环境变量（xxx） > 默认值。
 * 这样同一份代码在本地、测试、生产都能跑：
 * 生产用环境变量注入，本地用 application-local.yml 覆盖，也可以在启动命令里临时 -D 覆盖。
 * <p>
 * 注意：这里刻意不在代码里写死任何真实密钥，
 * 默认值一律是公开的「仅供本地开发」占位值，生产环境必须覆盖。
 */
public final class SecretUtil {

    private SecretUtil() {
    }

    /**
     * 读取一个配置项，取不到时返回默认值。
     *
     * @param name         配置名，同时作为系统属性名和环境变量名
     * @param defaultValue 取不到时的默认值
     */
    public static String get(String name, String defaultValue) {
        String value = System.getProperty(name);
        if (isBlank(value)) {
            value = System.getenv(name);
        }
        return isBlank(value) ? defaultValue : value;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
