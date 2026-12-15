package com.itpeppapig.infinitechat.contactservice.data.AddFriend;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class AddFriendResponse {

    /**
     * 是否重复申请：之前已经发过、对方还没处理时不会再新建一条
     */
    private Boolean duplicated;

    /**
     * 给前端直接展示的提示语
     */
    private String message;

}
