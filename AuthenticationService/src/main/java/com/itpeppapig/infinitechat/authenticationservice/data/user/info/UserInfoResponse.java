package com.itpeppapig.infinitechat.authenticationservice.data.user.info;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 当前登录用户资料。「我的」页面用它展示账号、头像、昵称等信息。
 */
@Data
@Accessors(chain = true)
public class UserInfoResponse {

    private String userId;

    private String userName;

    private String nickname;

    private String avatar;

    private String signature;

    private Integer gender;

    private String phone;

    private String email;

    /**
     * 登录账号：手机号优先，没有手机号就用邮箱
     */
    private String account;

}
