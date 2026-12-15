package com.itpeppapig.infinitechat.momentservice.data.listMoment;

import lombok.Data;
import lombok.experimental.Accessors;

import javax.validation.constraints.NotNull;

@Data
@Accessors(chain = true)
public class MomentListRequest {

    /**
     * 当前登录用户（路径上的 userId）
     */
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /**
     * 增量同步用：只返回该时间之后发布的动态，可为空
     */
    private String time;

    private int pageNum = 1;

    private int pageSize = 50;
}
