package com.itpeppapig.infinitechat.contactservice.service;

import com.itpeppapig.infinitechat.contactservice.data.ExitGroup.ExitGroupRequest;
import com.itpeppapig.infinitechat.contactservice.data.ExitGroup.ExitGroupResponse;

/**
 * 退出群聊服务接口
 */
public interface ExitGroupService {
    ExitGroupResponse exitGroup(ExitGroupRequest request);
}