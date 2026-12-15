package com.itpeppapig.infinitechat.contactservice.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.itpeppapig.infinitechat.contactservice.data.BlockFriend.BlockFriendRequest;
import com.itpeppapig.infinitechat.contactservice.data.BlockFriend.BlockFriendResponse;
import com.itpeppapig.infinitechat.contactservice.data.DeleteFriend.DeleteFriendRequest;
import com.itpeppapig.infinitechat.contactservice.data.DeleteFriend.DeleteFriendResponse;
import com.itpeppapig.infinitechat.contactservice.data.FriendDetail.FriendDetailRequest;
import com.itpeppapig.infinitechat.contactservice.data.FriendDetail.FriendDetailResponse;
import com.itpeppapig.infinitechat.contactservice.data.FriendList.FriendListRequest;
import com.itpeppapig.infinitechat.contactservice.data.FriendList.FriendListResponse;
import com.itpeppapig.infinitechat.contactservice.data.ModifyApply.ModifyApplyResponse;
import com.itpeppapig.infinitechat.contactservice.data.SearchUser.SearchUserRequest;
import com.itpeppapig.infinitechat.contactservice.data.SearchUser.SearchUserResponse;
import com.itpeppapig.infinitechat.contactservice.model.Friend;

import java.util.List;

public interface FriendService extends IService<Friend> {
    SearchUserResponse searchUser(SearchUserRequest request);

    DeleteFriendResponse deleteFriend(DeleteFriendRequest request);

    BlockFriendResponse blockFriend(BlockFriendRequest request);

    ModifyApplyResponse addFriend(Long userId, Long friendId) throws Exception;

    FriendDetailResponse getFriendDetails(FriendDetailRequest request);

    /**
     * 通讯录列表（前端 GET /api/v1/contact/{userUuid}/friend 走这里）
     */
    FriendListResponse getFriendList(FriendListRequest request);
}