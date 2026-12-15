package com.itpeppapig.infinitechat.momentservice.data.listMoment;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 离线期间的互动通知
 * noticeType = 1 表示最新一条互动的头像，noticeType = 2 表示未读总数
 */
@Data
@Accessors(chain = true)
public class MomentNoticeVO {

    private Integer noticeType;

    private String avatar;

    private Integer total;
}
