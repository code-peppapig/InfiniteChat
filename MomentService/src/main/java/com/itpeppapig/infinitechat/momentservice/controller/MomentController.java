package com.itpeppapig.infinitechat.momentservice.controller;

import com.itpeppapig.infinitechat.momentservice.common.Result;
import com.itpeppapig.infinitechat.momentservice.data.createComment.CreateCommentRequest;
import com.itpeppapig.infinitechat.momentservice.data.createComment.CreateCommentResponse;
import com.itpeppapig.infinitechat.momentservice.data.createComment.MomentCommentDTO;
import com.itpeppapig.infinitechat.momentservice.data.createLike.CreateLikeRequest;
import com.itpeppapig.infinitechat.momentservice.data.createLike.CreateLikeResponse;
import com.itpeppapig.infinitechat.momentservice.data.createMoment.CreateMomentRequest;
import com.itpeppapig.infinitechat.momentservice.data.createMoment.CreateMomentResponse;
import com.itpeppapig.infinitechat.momentservice.data.deleteComment.DeleteCommentRequest;
import com.itpeppapig.infinitechat.momentservice.data.deleteComment.DeleteCommentResponse;
import com.itpeppapig.infinitechat.momentservice.data.deleteLike.DeleteLikeRequest;
import com.itpeppapig.infinitechat.momentservice.data.deleteLike.DeleteLikeResponse;
import com.itpeppapig.infinitechat.momentservice.data.deleteMoment.DeleteMomentRequest;
import com.itpeppapig.infinitechat.momentservice.data.deleteMoment.DeleteMomentResponse;
import com.itpeppapig.infinitechat.momentservice.data.listMoment.MomentListRequest;
import com.itpeppapig.infinitechat.momentservice.data.listMoment.MomentListResponse;
import com.itpeppapig.infinitechat.momentservice.data.listMoment.MomentNoticeVO;
import com.itpeppapig.infinitechat.momentservice.service.MomentCommentService;
import com.itpeppapig.infinitechat.momentservice.service.MomentLikeService;
import com.itpeppapig.infinitechat.momentservice.service.MomentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotNull;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/moment")
@RequiredArgsConstructor
public class MomentController {
    @Autowired
    private MomentService momentService;

    @Autowired
    private MomentLikeService momentLikeService;

    @Autowired
    private MomentCommentService momentCommentService;

    @PostMapping("")
    public Result<CreateMomentResponse> createMoment(@Valid @RequestBody CreateMomentRequest request) throws Exception {
        CreateMomentResponse response = momentService.createMoment(request);

        return Result.OK(response);
    }

    /**
     * 好友动态流（自己 + 好友发布的）
     */
    @GetMapping("/list/{userId}")
    public Result<MomentListResponse> momentList(@PathVariable Long userId,
                                                  @RequestParam(value = "time", required = false) String time,
                                                  @RequestParam(value = "pageNum", required = false, defaultValue = "1") int pageNum,
                                                  @RequestParam(value = "pageSize", required = false, defaultValue = "50") int pageSize) {
        MomentListRequest request = new MomentListRequest()
                .setUserId(userId)
                .setTime(time)
                .setPageNum(pageNum)
                .setPageSize(pageSize);

        return Result.OK(momentService.getMomentList(request));
    }

    /**
     * 我自己发布的动态
     */
    @GetMapping("/list/self/{userId}")
    public Result<MomentListResponse> myMomentList(@PathVariable Long userId,
                                                    @RequestParam(value = "time", required = false) String time,
                                                    @RequestParam(value = "pageNum", required = false, defaultValue = "1") int pageNum,
                                                    @RequestParam(value = "pageSize", required = false, defaultValue = "50") int pageSize) {
        MomentListRequest request = new MomentListRequest()
                .setUserId(userId)
                .setTime(time)
                .setPageNum(pageNum)
                .setPageSize(pageSize);

        return Result.OK(momentService.getSelfMomentList(request));
    }

    /**
     * 离线期间我的动态收到的点赞 / 评论通知
     */
    @GetMapping("/offline/notice/{userId}")
    public Result<List<MomentNoticeVO>> offlineNotice(@PathVariable Long userId,
                                                       @RequestParam(value = "time", required = false) String time) {
        return Result.OK(momentService.getOfflineNotice(userId, time));
    }

    @DeleteMapping("/{momentId}")
    public Result<DeleteMomentResponse> deleteMoment(@Valid @ModelAttribute DeleteMomentRequest request) {
        DeleteMomentResponse response = momentService.deleteMoment(request);

       return Result.OK(response);
    }

    @PostMapping("/like/{momentId}")
    public Result<CreateLikeResponse> likeMoment(@PathVariable Long momentId, @Valid @RequestBody CreateLikeRequest request) throws Exception {
        CreateLikeResponse response = momentLikeService.likeMomentResponse(momentId, request);

        return Result.OK(response);
    }

    @DeleteMapping("/like/{momentId}")
    public Result<DeleteLikeResponse> deleteLikeMoment(@Valid @ModelAttribute DeleteLikeRequest request) {
        DeleteLikeResponse response = momentLikeService.deleteLikeMoment(request);

        return Result.OK(response);
    }

    @PostMapping("/comment/{momentId}")
    public Result<CreateCommentResponse> createMoment(
            @NotNull(message = "朋友圈 ID 不能为空") @PathVariable("momentId") Long momentId,
            @Valid @RequestBody MomentCommentDTO momentCommentDTO) throws Exception {
        CreateCommentRequest request = new CreateCommentRequest()
                .setMomentId(momentId)
                .setMomentCommentDTO(momentCommentDTO);


        CreateCommentResponse response = momentCommentService.createComment(request);

        return Result.OK(response);
    }

    @DeleteMapping("/comment/{momentId}")
    public Result<DeleteCommentResponse> deleteComment(@Valid @ModelAttribute DeleteCommentRequest request) {
        DeleteCommentResponse response = momentCommentService.deleteComment(request);

        return Result.OK(response);
    }


}