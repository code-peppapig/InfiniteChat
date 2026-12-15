package com.itpeppapig.infinitechat.contactservice.controller;

import com.itpeppapig.infinitechat.contactservice.common.Result;
import com.itpeppapig.infinitechat.contactservice.data.AddFriend.AddFriendRequest;
import com.itpeppapig.infinitechat.contactservice.data.AddFriend.AddFriendResponse;
import com.itpeppapig.infinitechat.contactservice.data.ApplyList.ApplyListRequest;
import com.itpeppapig.infinitechat.contactservice.data.ApplyList.ApplyListResponse;
import com.itpeppapig.infinitechat.contactservice.data.Balance.BalanceResponse;
import com.itpeppapig.infinitechat.contactservice.data.BlockFriend.BlockFriendRequest;
import com.itpeppapig.infinitechat.contactservice.data.BlockFriend.BlockFriendResponse;
import com.itpeppapig.infinitechat.contactservice.data.CreateGroup.CreateGroupRequest;
import com.itpeppapig.infinitechat.contactservice.data.CreateGroup.CreateGroupResponse;
import com.itpeppapig.infinitechat.contactservice.data.DeleteFriend.DeleteFriendRequest;
import com.itpeppapig.infinitechat.contactservice.data.DeleteFriend.DeleteFriendResponse;
import com.itpeppapig.infinitechat.contactservice.data.ExitGroup.ExitGroupRequest;
import com.itpeppapig.infinitechat.contactservice.data.ExitGroup.ExitGroupResponse;
import com.itpeppapig.infinitechat.contactservice.data.FriendDetail.FriendDetailRequest;
import com.itpeppapig.infinitechat.contactservice.data.FriendDetail.FriendDetailResponse;
import com.itpeppapig.infinitechat.contactservice.data.FriendList.FriendListRequest;
import com.itpeppapig.infinitechat.contactservice.data.FriendList.FriendListResponse;
import com.itpeppapig.infinitechat.contactservice.data.GetGroupMembers.GroupMembersRequest;
import com.itpeppapig.infinitechat.contactservice.data.GetGroupMembers.GroupMembersResponse;
import com.itpeppapig.infinitechat.contactservice.data.InviteGroup.InviteGroupRequest;
import com.itpeppapig.infinitechat.contactservice.data.InviteGroup.InviteGroupResponse;
import com.itpeppapig.infinitechat.contactservice.data.KickGroup.KickGroupMembersRequest;
import com.itpeppapig.infinitechat.contactservice.data.KickGroup.KickGroupMembersResponse;
import com.itpeppapig.infinitechat.contactservice.data.ModifyApply.ModifyApplyRequest;
import com.itpeppapig.infinitechat.contactservice.data.ModifyApply.ModifyApplyResponse;
import com.itpeppapig.infinitechat.contactservice.data.SearchUser.SearchUserRequest;
import com.itpeppapig.infinitechat.contactservice.data.SearchUser.SearchUserResponse;
import com.itpeppapig.infinitechat.contactservice.data.UnreadApply.UnreadApplyRequest;
import com.itpeppapig.infinitechat.contactservice.data.UnreadApply.UnreadApplyResponse;
import com.itpeppapig.infinitechat.contactservice.mapper.UserBalanceMapper;
import com.itpeppapig.infinitechat.contactservice.model.UserBalance;
import com.itpeppapig.infinitechat.contactservice.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1/contact")
public class ContactController {
    @Autowired
    private FriendService friendService;

    @Autowired
    private UserBalanceMapper userBalanceMapper;

    @Autowired
    private ApplyFriendService applyFriendService;

    @Autowired
    private SessionService sessionService;

    @Autowired
    private GroupService groupService;

    @Autowired
    private GetGroupMembersService getGroupMembersService;

    @Autowired
    private KickGroupService kickGroupMembers;

    @Autowired
    private ExitGroupService exitGroupService;


    /**
     * 查询用户余额。没有 user_balance 记录时按 0 返回，避免前端报错。
     */
    @GetMapping("/balance/{userId}")
    public Result<BalanceResponse> getBalance(@PathVariable("userId") Long userId) {
        UserBalance userBalance = userBalanceMapper.selectById(userId);
        BalanceResponse response = new BalanceResponse()
                .setUserId(String.valueOf(userId))
                .setBalance(userBalance != null && userBalance.getBalance() != null
                        ? userBalance.getBalance()
                        : BigDecimal.ZERO);

        return Result.OK(response);
    }

    @GetMapping("/{userUuid}/user")
    public Result<SearchUserResponse> searchUser(@Valid @ModelAttribute SearchUserRequest request){
        SearchUserResponse response = friendService.searchUser(request);

        return Result.OK(response);
    }

    @PostMapping("/{userUuid}/friend/{receiveUserUuid}")
    public Result<AddFriendResponse> addFriend(
            @NotNull(message = "发起人不能为空") @PathVariable("userUuid") String userUuid,
            @NotNull(message = "接受者不能为空") @PathVariable("receiveUserUuid") String receiveUserUuid,
            @RequestBody AddFriendRequest request) throws Exception {


        AddFriendResponse response = applyFriendService.addFriend(userUuid, receiveUserUuid, request);

        return Result.OK(response);
    }

    @GetMapping("/{userUuid}/applyCount")
    public Result<UnreadApplyResponse> getUnreadApplyCount(@Valid @ModelAttribute UnreadApplyRequest request) {
        UnreadApplyResponse response = applyFriendService.getUnreadApply(request);

        return Result.OK(response);
    }

    @GetMapping("/{userUuid}/apply")
    public Result<ApplyListResponse> getApplyList(@Valid @ModelAttribute ApplyListRequest request) {
        ApplyListResponse response = applyFriendService.getApplyList(request);

        return Result.OK(response);
    }

    @PostMapping("/{userUuid}/application/{status}")
    public Result<ModifyApplyResponse> modifyFriendApplicationStatus(@Valid @ModelAttribute ModifyApplyRequest request) throws Exception {
        ModifyApplyResponse response = applyFriendService.modifyApply(request);

        return Result.OK(response);
    }

    @DeleteMapping("/{userUuid}/friend/{receiveUserUuid}")
    public Result<DeleteFriendResponse> deleteFriend(@Valid @ModelAttribute DeleteFriendRequest request) {
        DeleteFriendResponse response = friendService.deleteFriend(request);

        return Result.OK(response);
    }

    @PostMapping("/{userUuid}/block/{receiveUserUuid}")
    public Result<BlockFriendResponse> blockFriend(@Valid @ModelAttribute BlockFriendRequest request) {
        BlockFriendResponse response = friendService.blockFriend(request);

        return Result.OK(response);
    }

    /**
     * 通讯录列表。必须放在 /{userUuid}/friend/{friendUuid} 之前声明也无所谓，
     * Spring 会优先匹配路径段数更多的那个，两者不会冲突。
     */
    @GetMapping("/{userUuid}/friend")
    public Result<FriendListResponse> getFriendList(@Valid @ModelAttribute FriendListRequest request) {
        FriendListResponse response = friendService.getFriendList(request);

        return Result.OK(response);
    }

    @GetMapping("/{userUuid}/friend/{friendUuid}")
    public Result<FriendDetailResponse> getFriendDetail(@Valid @ModelAttribute FriendDetailRequest request) {
        FriendDetailResponse response = friendService.getFriendDetails(request);

        return Result.OK(response);
    }


    @PostMapping("/groups")
    public Result<CreateGroupResponse> createGroup(@Valid @RequestBody CreateGroupRequest request) {
        CreateGroupResponse response = sessionService.createGroup(request);

        return Result.OK(response);
    }


    @PostMapping("/group/invite")
    public Result<InviteGroupResponse> inviteGroup(@Valid @RequestBody InviteGroupRequest inviteGroupRequest) throws Exception {
        InviteGroupResponse response = groupService.inviteGroup(inviteGroupRequest);

        return Result.OK(response);
    }


    @PostMapping("/group/kick")
    public Result<KickGroupMembersResponse> kickGroupMembers(@Valid @RequestBody KickGroupMembersRequest request) {
        KickGroupMembersResponse response = kickGroupMembers.kickGroupMembers(request);

        return Result.OK(response);
    }


    @PostMapping("/group/exit")
    public Result<ExitGroupResponse> exitGroup(@RequestBody ExitGroupRequest groupExitRequest) {
        ExitGroupResponse response = exitGroupService.exitGroup(groupExitRequest);

        return Result.OK(response);
    }

    @GetMapping("/group/{sessionId}/members")
    public Result<GroupMembersResponse> getGroupMembers(@Valid GroupMembersRequest request) {
        GroupMembersResponse response = getGroupMembersService.getGroupMembers(request);

        return Result.OK(response);
    }
}