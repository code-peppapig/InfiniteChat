package com.itpeppapig.infinitechat.contactservice.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.itpeppapig.infinitechat.contactservice.data.CreateGroup.CreateGroupRequest;
import com.itpeppapig.infinitechat.contactservice.data.CreateGroup.CreateGroupResponse;
import com.itpeppapig.infinitechat.contactservice.model.Session;

public interface SessionService extends IService<Session> {
    CreateGroupResponse createGroup(CreateGroupRequest request);
}