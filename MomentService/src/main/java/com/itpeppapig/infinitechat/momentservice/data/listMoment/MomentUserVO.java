package com.itpeppapig.infinitechat.momentservice.data.listMoment;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 点赞/评论的用户简要信息
 */
@Data
@Accessors(chain = true)
public class MomentUserVO {

    private String userId;

    private String userName;

    private String avatar;
}
