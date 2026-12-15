package com.itpeppapig.infinitechat.momentservice.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.itpeppapig.infinitechat.momentservice.data.createComment.CreateCommentRequest;
import com.itpeppapig.infinitechat.momentservice.data.createComment.CreateCommentResponse;
import com.itpeppapig.infinitechat.momentservice.data.deleteComment.DeleteCommentRequest;
import com.itpeppapig.infinitechat.momentservice.data.deleteComment.DeleteCommentResponse;
import com.itpeppapig.infinitechat.momentservice.model.MomentComment;

public interface MomentCommentService extends IService<MomentComment> {

   CreateCommentResponse createComment(CreateCommentRequest request) throws Exception;

   DeleteCommentResponse deleteComment(DeleteCommentRequest request);
}