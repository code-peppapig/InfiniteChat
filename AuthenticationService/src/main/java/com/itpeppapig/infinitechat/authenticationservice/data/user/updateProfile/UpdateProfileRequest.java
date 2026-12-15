package com.itpeppapig.infinitechat.authenticationservice.data.user.updateProfile;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Size;

/**
 * 更新个人资料（个性签名 / 性别）。
 * <p>
 * 两个字段都可以不传——传哪个就改哪个，没传的保持原样。
 */
@Data
public class UpdateProfileRequest {

    /**
     * 个性签名，对应 user.signature（varchar(255)）
     */
    @Size(max = 255, message = "个性签名不能超过255个字符")
    private String signature;

    /**
     * 性别：0男 1女 2保密（与建表 SQL 的约定一致）
     */
    @Min(value = 0, message = "性别取值不合法")
    @Max(value = 2, message = "性别取值不合法")
    private Integer gender;
}
