package com.itpeppapig.infinitechat.contactservice.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.itpeppapig.infinitechat.contactservice.mapper.UserMapper;
import com.itpeppapig.infinitechat.contactservice.model.User;
import com.itpeppapig.infinitechat.contactservice.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {
}