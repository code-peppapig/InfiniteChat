package com.itpeppapig.infinitechat.contactservice.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.itpeppapig.infinitechat.contactservice.mapper.UserSessionMapper;
import com.itpeppapig.infinitechat.contactservice.model.UserSession;
import com.itpeppapig.infinitechat.contactservice.service.UserSessionService;
import org.springframework.stereotype.Service;

@Service
public class UserSessionServiceImpl extends ServiceImpl<UserSessionMapper, UserSession> implements UserSessionService {
}