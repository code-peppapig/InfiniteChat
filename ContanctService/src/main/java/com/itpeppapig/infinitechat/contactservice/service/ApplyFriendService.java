package com.itpeppapig.infinitechat.contactservice.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.itpeppapig.infinitechat.contactservice.data.AddFriend.AddFriendRequest;
import com.itpeppapig.infinitechat.contactservice.data.AddFriend.AddFriendResponse;
import com.itpeppapig.infinitechat.contactservice.data.ApplyList.ApplyListRequest;
import com.itpeppapig.infinitechat.contactservice.data.ApplyList.ApplyListResponse;
import com.itpeppapig.infinitechat.contactservice.data.ModifyApply.ModifyApplyRequest;
import com.itpeppapig.infinitechat.contactservice.data.ModifyApply.ModifyApplyResponse;
import com.itpeppapig.infinitechat.contactservice.data.UnreadApply.UnreadApplyRequest;
import com.itpeppapig.infinitechat.contactservice.data.UnreadApply.UnreadApplyResponse;
import com.itpeppapig.infinitechat.contactservice.model.ApplyFriend;

public interface ApplyFriendService extends IService<ApplyFriend> {
    /**
     * 添加好友
     */
    AddFriendResponse addFriend(String userUuid, String receiveUserUuid, AddFriendRequest request) throws Exception;

    /**
     * 获取好友申请列表
     */
    ApplyListResponse getApplyList(ApplyListRequest request);

    UnreadApplyResponse getUnreadApply(UnreadApplyRequest request);

    ModifyApplyResponse modifyApply(ModifyApplyRequest request) throws Exception;

}