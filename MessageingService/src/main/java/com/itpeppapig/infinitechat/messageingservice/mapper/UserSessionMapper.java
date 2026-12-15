package com.itpeppapig.infinitechat.messageingservice.mapper;


import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.itpeppapig.infinitechat.messageingservice.model.UserSession;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
* @author Zzw
* @description 针对表【user_session(用户会话关系表)】的数据库操作Mapper
* @createDate 2024-10-17 11:02:09
* @Entity generator.domain.UserSession
*/
@Mapper
public interface UserSessionMapper extends BaseMapper<UserSession> {

    /**
     * 查询两个用户之间共有的单聊 sessionId。
     * <p>
     * 用来在发送消息时定位「这两个人对应的单聊会话」——
     * 前端单聊只传 sessionId=0，消息落库后就没法按会话把历史消息查出来。
     * <p>
     * 按 session_id 升序（雪花 ID 递增，等价于创建时间升序），
     * 保证并发建出多个会话时，各处取到的都是同一个（最早的那个）。
     */
    @Select("SELECT us1.session_id " +
            "FROM user_session us1 " +
            "INNER JOIN user_session us2 ON us1.session_id = us2.session_id " +
            "INNER JOIN session s ON us1.session_id = s.id " +
            "WHERE us1.user_id = #{userId1} " +
            "AND us2.user_id = #{userId2} " +
            "AND s.type = 1 " +
            "AND s.status = 1 " +
            "AND us1.status = 1 " +
            "AND us2.status = 1 " +
            "ORDER BY us1.session_id ASC")
    List<Long> findCommonSingleChatSessionIds(@Param("userId1") Long userId1,
                                               @Param("userId2") Long userId2);

}
