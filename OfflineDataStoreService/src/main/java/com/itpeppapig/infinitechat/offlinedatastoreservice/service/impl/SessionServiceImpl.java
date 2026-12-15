package com.itpeppapig.infinitechat.offlinedatastoreservice.service.impl;


import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.itpeppapig.infinitechat.offlinedatastoreservice.mapper.SessionMapper;
import com.itpeppapig.infinitechat.offlinedatastoreservice.model.Session;
import com.itpeppapig.infinitechat.offlinedatastoreservice.service.SessionService;
import org.springframework.stereotype.Service;

@Service
public class SessionServiceImpl extends ServiceImpl<SessionMapper, Session>
    implements SessionService {

}




