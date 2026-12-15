package com.itpeppapig.infinitechat.authenticationservice.data.user.updateProfile;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 更新个人资料的结果
 */
@Data
@Accessors(chain = true)
public class UpdateProfileResponse {

    private String userId;

    /**
     * 个性签名
     */
    private String signature;

    /**
     * 性别：0男 1女 2保密
     */
    private Integer gender;
}
