package com.itpeppapig.infinitechat.momentservice.data.listMoment;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Date;
import java.util.List;

@Data
@Accessors(chain = true)
public class MomentVO {

    private String momentId;

    private String userId;

    private String userName;

    private String avatar;

    private String text;

    /**
     * 图片地址列表（库里存的是 JSON 字符串，这里已解析成数组）
     */
    private List<String> mediaUrls;

    private Date createTime;

    private int likeCount;

    private int commentCount;

    /**
     * 当前登录用户是否已点赞
     */
    private boolean liked;

    /**
     * 当前登录用户那条点赞的 id（取消点赞时要用）
     */
    private String myLikeId;

    private List<MomentUserVO> likes;

    private List<MomentCommentVO> comments;
}
