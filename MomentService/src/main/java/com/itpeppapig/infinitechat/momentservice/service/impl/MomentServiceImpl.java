package com.itpeppapig.infinitechat.momentservice.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Snowflake;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.itpeppapig.infinitechat.momentservice.Exception.DatabaseException;
import com.itpeppapig.infinitechat.momentservice.Exception.UserException;
import com.itpeppapig.infinitechat.momentservice.constants.ConfigEnum;
import com.itpeppapig.infinitechat.momentservice.constants.ErrorEnum;
import com.itpeppapig.infinitechat.momentservice.constants.MomentConstants;
import com.itpeppapig.infinitechat.momentservice.data.createMoment.CreateMomentRequest;
import com.itpeppapig.infinitechat.momentservice.data.createMoment.CreateMomentResponse;
import com.itpeppapig.infinitechat.momentservice.data.deleteMoment.DeleteMomentRequest;
import com.itpeppapig.infinitechat.momentservice.data.deleteMoment.DeleteMomentResponse;
import com.itpeppapig.infinitechat.momentservice.data.listMoment.MomentListRequest;
import com.itpeppapig.infinitechat.momentservice.data.listMoment.MomentListResponse;
import com.itpeppapig.infinitechat.momentservice.data.listMoment.MomentNoticeVO;
import com.itpeppapig.infinitechat.momentservice.data.listMoment.MomentCommentVO;
import com.itpeppapig.infinitechat.momentservice.data.listMoment.MomentUserVO;
import com.itpeppapig.infinitechat.momentservice.data.listMoment.MomentVO;
import com.itpeppapig.infinitechat.momentservice.mapper.MomentMapper;
import com.itpeppapig.infinitechat.momentservice.model.Moment;
import com.itpeppapig.infinitechat.momentservice.model.MomentComment;
import com.itpeppapig.infinitechat.momentservice.model.MomentLike;
import com.itpeppapig.infinitechat.momentservice.model.User;
import com.itpeppapig.infinitechat.momentservice.service.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
public class MomentServiceImpl extends ServiceImpl<MomentMapper, Moment> implements MomentService {
    @Autowired
    private FriendService friendService;

    @Autowired
    private UserService userService;

    @Autowired
    private MomentLikeService momentLikeService;

    @Autowired
    private MomentCommentService momentCommentService;

    @Autowired
    private MomentNotificationService notificationService;

    private final Gson gson = new Gson();

    @Override
    public CreateMomentResponse createMoment(CreateMomentRequest request) throws Exception {
        Long userId = Long.valueOf(request.getUserId());

        return crateMomentWithNotification(userId, request.getText(), request.getMediaUrls());
    }

    private CreateMomentResponse crateMomentWithNotification(Long userId, String text, List<String> mediaUrls) throws Exception {
        // 保存朋友圈
        CreateMomentResponse response = saveMoment(userId, text, mediaUrls);
        // 获取用户头像
        User user = userService.getById(userId);
        String avatar = user != null ? user.getAvatar() : null;

        // 发通知，发送给我的朋友
        List<Long> friendIds = friendService.getFriendIds(userId);

        // 发送朋友圈创建通知
        notificationService.sendMomentCreationNotification(userId, avatar, response.getMomentId(), friendIds);

        return response;
    }

    @Transactional(rollbackFor = Exception.class)
    public CreateMomentResponse saveMoment(Long userId, String text, List<String> urls) {
        // 将URL列表转换为JSON字符串
        String mediaUrls = gson.toJson(urls);

        // 创建朋友圈实体
        Moment moment = createMomentEntity(userId, text, mediaUrls);

        // 保存到数据库
        if (!this.save(moment)) {
            throw new DatabaseException(ErrorEnum.DATABASE_ERROR.getCode(),MomentConstants.ERROR_SAVE_FAILED);
        }

        // 转换为VO对象返回
        return convertToMomentVO(moment, urls);
    }

    private Moment createMomentEntity(Long userId, String text, String mediaUrls) {
        Moment moment = new Moment();

        Snowflake snowflake = createSnowflake();
        moment.setUserId(userId);
        moment.setText(text);
        moment.setMediaUrl(mediaUrls);
        moment.setMomentId(snowflake.nextId());

        return moment;
    }

    private Snowflake createSnowflake() {
        return IdUtil.getSnowflake(
                Integer.parseInt(ConfigEnum.WORKED_ID.getValue()),
                Integer.parseInt(ConfigEnum.DATACENTER_ID.getValue())
        );
    }

    private CreateMomentResponse convertToMomentVO(Moment moment, List<String> urls) {
        CreateMomentResponse response = new CreateMomentResponse();
        BeanUtil.copyProperties(moment, response);
        response.setMediaUrls(urls);
        return response;
    }


    @Override
    public Long getMomentOwnerId(Long momentId) {
        Moment moment = this.getById(momentId);

        return moment != null ? moment.getUserId() : null;
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public DeleteMomentResponse deleteMoment(DeleteMomentRequest request) {
        Moment moment = validateMomentOwnership(request.getMomentId(), request.getUserId());

        deleteAssociatedData(request.getMomentId());
        // 标记为删除状态
        moment.setDeleteTime(new Date());
        moment.setUpdateTime(new Date());

        // 更新朋友圈记录
        QueryWrapper<Moment> queryWrapper = createMomentOwnerQuery(request.getMomentId(), request.getUserId());
        boolean update = this.update(moment, queryWrapper);

        if (!update){
            throw new DatabaseException(ErrorEnum.DATABASE_ERROR.getCode(), ErrorEnum.DATABASE_ERROR.getMessage());
        }


        return new DeleteMomentResponse().setMessage(MomentConstants.DELETE_MOMENT_SUCCESS_MSG);
    }

    private Moment validateMomentOwnership(Long momentId, Long userId) {
        QueryWrapper<Moment> queryWrapper = createMomentOwnerQuery(momentId, userId);
        Moment moment = this.getOne(queryWrapper);

        if (moment == null) {
            throw new UserException(ErrorEnum.DELETE_MOMENT_FAILED_MSG);
        }

        return moment;
    }

    private QueryWrapper<Moment> createMomentOwnerQuery(Long momentId, Long userId) {
        QueryWrapper<Moment> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(MomentConstants.FIELD_MOMENT_ID, momentId)
                .eq(MomentConstants.FIELD_USER_ID, userId);

        return queryWrapper;
    }

    private void deleteAssociatedData(Long momentId) {
        deleteAssociatedLikes(momentId);
        deleteAssociatedComments(momentId);
    }

    // 删除相关点赞方法保持不变
    private void deleteAssociatedLikes(Long momentId) {
        QueryWrapper<MomentLike> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(MomentConstants.FIELD_MOMENT_ID, momentId);

        momentLikeService.remove(queryWrapper);
    }


    private void deleteAssociatedComments(Long momentId) {
        QueryWrapper<MomentComment> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(MomentConstants.FIELD_MOMENT_ID, momentId);

        momentCommentService.remove(queryWrapper);
    }

    // ==================== 动态列表查询 ====================

    @Override
    public MomentListResponse getMomentList(MomentListRequest request) {
        Long userId = request.getUserId();
        List<Long> userIds = new ArrayList<>();
        userIds.add(userId);
        List<Long> friendIds = friendService.getFriendIds(userId);
        if (friendIds != null) {
            userIds.addAll(friendIds);
        }
        return queryMoments(userIds, request);
    }

    @Override
    public MomentListResponse getSelfMomentList(MomentListRequest request) {
        return queryMoments(Collections.singletonList(request.getUserId()), request);
    }

    private MomentListResponse queryMoments(List<Long> userIds, MomentListRequest request) {
        QueryWrapper<Moment> wrapper = new QueryWrapper<>();
        wrapper.in("user_id", userIds)
                .isNull("delete_time")
                .orderByDesc("create_time");
        if (StringUtils.hasText(request.getTime())) {
            wrapper.gt("create_time", request.getTime());
        }
        int pageSize = request.getPageSize() > 0 ? request.getPageSize() : 50;
        wrapper.last("LIMIT " + pageSize);

        List<Moment> moments = this.list(wrapper);
        if (moments.isEmpty()) {
            return new MomentListResponse().setTotal(0).setList(new ArrayList<>());
        }

        List<Long> momentIds = moments.stream().map(Moment::getMomentId).collect(Collectors.toList());

        QueryWrapper<MomentLike> likeWrapper = new QueryWrapper<>();
        likeWrapper.in("moment_id", momentIds).eq("is_delete", 0);
        List<MomentLike> likes = momentLikeService.list(likeWrapper);

        QueryWrapper<MomentComment> commentWrapper = new QueryWrapper<>();
        commentWrapper.in("moment_id", momentIds).eq("is_delete", 0);
        List<MomentComment> comments = momentCommentService.list(commentWrapper);

        // 一次性把涉及到的用户都查出来，避免 N+1
        Set<Long> relatedUserIds = new HashSet<>();
        moments.forEach(m -> relatedUserIds.add(m.getUserId()));
        likes.forEach(l -> relatedUserIds.add(l.getUserId()));
        comments.forEach(c -> relatedUserIds.add(c.getUserId()));
        Map<Long, User> userMap = new HashMap<>();
        if (!relatedUserIds.isEmpty()) {
            userMap = userService.listByIds(relatedUserIds).stream()
                    .collect(Collectors.toMap(User::getUserId, u -> u, (a, b) -> a));
        }

        Map<Long, List<MomentUserVO>> likeMap = new HashMap<>();
        Map<Long, Long> myLikeMap = new HashMap<>();
        for (MomentLike like : likes) {
            likeMap.computeIfAbsent(like.getMomentId(), k -> new ArrayList<>())
                    .add(toUserVO(userMap.get(like.getUserId()), like.getUserId()));
            if (request.getUserId().equals(like.getUserId())) {
                myLikeMap.put(like.getMomentId(), like.getLikeId());
            }
        }

        Map<Long, List<MomentCommentVO>> commentMap = new HashMap<>();
        for (MomentComment comment : comments) {
            MomentUserVO author = toUserVO(userMap.get(comment.getUserId()), comment.getUserId());
            commentMap.computeIfAbsent(comment.getMomentId(), k -> new ArrayList<>())
                    .add(new MomentCommentVO()
                            .setCommentId(String.valueOf(comment.getCommentId()))
                            .setUserId(author.getUserId())
                            .setUserName(author.getUserName())
                            .setAvatar(author.getAvatar())
                            .setComment(comment.getComment())
                            .setCreateTime(comment.getCreateTime()));
        }

        String currentUserId = String.valueOf(request.getUserId());
        List<MomentVO> result = new ArrayList<>();
        for (Moment moment : moments) {
            List<MomentUserVO> likeList = likeMap.getOrDefault(moment.getMomentId(), new ArrayList<>());
            List<MomentCommentVO> commentList = commentMap.getOrDefault(moment.getMomentId(), new ArrayList<>());
            MomentUserVO author = toUserVO(userMap.get(moment.getUserId()), moment.getUserId());

            result.add(new MomentVO()
                    .setMomentId(String.valueOf(moment.getMomentId()))
                    .setUserId(author.getUserId())
                    .setUserName(author.getUserName())
                    .setAvatar(author.getAvatar())
                    .setText(moment.getText())
                    .setMediaUrls(parseMediaUrls(moment.getMediaUrl()))
                    .setCreateTime(moment.getCreateTime())
                    .setLikeCount(likeList.size())
                    .setCommentCount(commentList.size())
                    .setLiked(likeList.stream().anyMatch(l -> currentUserId.equals(l.getUserId())))
                    .setMyLikeId(myLikeMap.get(moment.getMomentId()) != null
                            ? String.valueOf(myLikeMap.get(moment.getMomentId())) : null)
                    .setLikes(likeList)
                    .setComments(commentList));
        }

        return new MomentListResponse().setTotal(result.size()).setList(result);
    }

    private MomentUserVO toUserVO(User user, Long userId) {
        return new MomentUserVO()
                .setUserId(String.valueOf(userId))
                .setUserName(user != null && user.getUserName() != null ? user.getUserName() : "")
                .setAvatar(user != null ? user.getAvatar() : "");
    }

    private List<String> parseMediaUrls(String mediaUrl) {
        if (mediaUrl == null || mediaUrl.trim().isEmpty()) {
            return new ArrayList<>();
        }
        try {
            List<String> urls = gson.fromJson(mediaUrl, new TypeToken<List<String>>() {
            }.getType());
            return urls != null ? urls : new ArrayList<>();
        } catch (Exception e) {
            log.warn("朋友圈媒体地址解析失败：{}", mediaUrl);
            return new ArrayList<>();
        }
    }

    @Override
    public List<MomentNoticeVO> getOfflineNotice(Long userId, String time) {
        QueryWrapper<Moment> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId).isNull("delete_time");
        List<Moment> mine = this.list(wrapper);

        List<MomentNoticeVO> notices = new ArrayList<>();
        String latestAvatar = "";
        int total = 0;

        if (!mine.isEmpty()) {
            List<Long> momentIds = mine.stream().map(Moment::getMomentId).collect(Collectors.toList());

            QueryWrapper<MomentLike> likeWrapper = new QueryWrapper<>();
            likeWrapper.in("moment_id", momentIds)
                    .ne("user_id", userId)
                    .eq("is_delete", 0);
            QueryWrapper<MomentComment> commentWrapper = new QueryWrapper<>();
            commentWrapper.in("moment_id", momentIds)
                    .ne("user_id", userId)
                    .eq("is_delete", 0);
            if (StringUtils.hasText(time)) {
                likeWrapper.gt("create_time", time);
                commentWrapper.gt("create_time", time);
            }

            List<MomentLike> newLikes = momentLikeService.list(likeWrapper);
            List<MomentComment> newComments = momentCommentService.list(commentWrapper);
            total = newLikes.size() + newComments.size();

            Set<Long> actorIds = new HashSet<>();
            newLikes.forEach(l -> actorIds.add(l.getUserId()));
            newComments.forEach(c -> actorIds.add(c.getUserId()));
            if (!actorIds.isEmpty()) {
                Map<Long, User> actors = userService.listByIds(actorIds).stream()
                        .collect(Collectors.toMap(User::getUserId, u -> u, (a, b) -> a));
                for (User u : actors.values()) {
                    if (u.getAvatar() != null) {
                        latestAvatar = u.getAvatar();
                        break;
                    }
                }
            }
        }

        notices.add(new MomentNoticeVO().setNoticeType(1).setAvatar(latestAvatar).setTotal(0));
        notices.add(new MomentNoticeVO().setNoticeType(2).setAvatar("").setTotal(total));
        return notices;
    }

}