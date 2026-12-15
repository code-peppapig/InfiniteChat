package com.itpeppapig.infinitechat.contactservice.data.FriendList;

import lombok.Data;
import lombok.experimental.Accessors;

import javax.validation.constraints.NotNull;

@Data
@Accessors(chain = true)
public class FriendListRequest {

    @NotNull(message = "用户 uuid 不能为空")
    private Long userUuid;

    /**
     * 按昵称/备注模糊搜索，可为空
     */
    private String key;
}
