package com.itpeppapig.infinitechat.authenticationservice.constants.user;


import lombok.Getter;

@Getter
public enum ErrorEnum {

    SUCCESS(200, "ok"),
    REGISTER_ERROR(40001, "注册失败, 用户已存在"),
    CODE_ERROR(40002, "验证码错误"),
    LOGIN_ERROR(40003, "登录失败, 用户名或密码错误"),
    NO_USER_ERROR(40004, "用户不存在"),
    PARAM_ERROR(40005, "请填写手机号或邮箱"),
    PHONE_OR_EMAIL_ONLY(40006, "手机号与邮箱只能选一个"),

    SYSTEM_ERROR(50000, "系统内部异常"),
    UPDATE_AVATAR_ERROR(50011, "更新头像失败");



    private final int code;

    private final String message;

    ErrorEnum(int code, String message) {
        this.code = code;
        this.message = message;
    }

}
