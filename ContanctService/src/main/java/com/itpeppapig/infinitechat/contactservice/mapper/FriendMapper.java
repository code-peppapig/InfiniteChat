package com.itpeppapig.infinitechat.contactservice.mapper;

import com.github.yulichang.base.MPJBaseMapper;
import com.itpeppapig.infinitechat.contactservice.model.Friend;
import org.apache.ibatis.annotations.Mapper;

/**
 * 继承 MPJBaseMapper 才能用连表查询（selectJoinList），通讯录列表需要 join user 表
 */
@Mapper
public interface FriendMapper extends MPJBaseMapper<Friend> {

}
