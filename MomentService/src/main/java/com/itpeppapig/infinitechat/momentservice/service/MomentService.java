package com.itpeppapig.infinitechat.momentservice.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.itpeppapig.infinitechat.momentservice.common.Result;
import com.itpeppapig.infinitechat.momentservice.data.createMoment.CreateMomentRequest;
import com.itpeppapig.infinitechat.momentservice.data.createMoment.CreateMomentResponse;
import com.itpeppapig.infinitechat.momentservice.data.deleteMoment.DeleteMomentRequest;
import com.itpeppapig.infinitechat.momentservice.data.deleteMoment.DeleteMomentResponse;
import com.itpeppapig.infinitechat.momentservice.data.listMoment.MomentListRequest;
import com.itpeppapig.infinitechat.momentservice.data.listMoment.MomentListResponse;
import com.itpeppapig.infinitechat.momentservice.data.listMoment.MomentNoticeVO;
import com.itpeppapig.infinitechat.momentservice.model.Moment;

import java.util.List;

public interface MomentService extends IService<Moment> {
    CreateMomentResponse createMoment(CreateMomentRequest request) throws Exception;

    DeleteMomentResponse deleteMoment(DeleteMomentRequest request);

    Long getMomentOwnerId(Long momentId);

    /**
     * 好友动态流（自己 + 好友发布的动态，按时间倒序）
     */
    MomentListResponse getMomentList(MomentListRequest request);

    /**
     * 我自己发布的动态
     */
    MomentListResponse getSelfMomentList(MomentListRequest request);

    /**
     * 离线期间我的动态收到的点赞/评论通知
     */
    List<MomentNoticeVO> getOfflineNotice(Long userId, String time);
}