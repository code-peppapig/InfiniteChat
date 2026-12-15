package com.itpeppapig.infinitechat.momentservice.data.listMoment;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Date;

@Data
@Accessors(chain = true)
public class MomentCommentVO {

    private String commentId;

    private String userId;

    private String userName;

    private String avatar;

    private String comment;

    private Date createTime;
}
