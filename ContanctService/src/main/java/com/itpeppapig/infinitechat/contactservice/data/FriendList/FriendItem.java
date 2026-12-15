package com.itpeppapig.infinitechat.contactservice.data.FriendList;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 通讯录列表项：好友基础信息
 */
@Data
@Accessors(chain = true)
public class FriendItem {

    /**
     * 好友的用户 ID（字符串形式，与前端保持字符串比较）
     */
    private String userUuid;

    private String userName;

    private String avatar;

    private String signature;

    private String phone;

    private String email;

    private Integer gender;
}
