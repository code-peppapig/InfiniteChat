package com.itpeppapig.infinitechat.authenticationservice.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.itpeppapig.infinitechat.authenticationservice.data.user.info.UserInfoResponse;
import com.itpeppapig.infinitechat.authenticationservice.data.user.login.LoginRequest;
import com.itpeppapig.infinitechat.authenticationservice.data.user.login.LoginResponse;
import com.itpeppapig.infinitechat.authenticationservice.data.user.loginCode.LoginCodeRequest;
import com.itpeppapig.infinitechat.authenticationservice.data.user.loginCode.LoginCodeResponse;
import com.itpeppapig.infinitechat.authenticationservice.data.user.register.RegisterRequest;
import com.itpeppapig.infinitechat.authenticationservice.data.user.register.RegisterResponse;
import com.itpeppapig.infinitechat.authenticationservice.data.user.updateAvatar.UpdateAvatarRequest;
import com.itpeppapig.infinitechat.authenticationservice.data.user.updateProfile.UpdateProfileRequest;
import com.itpeppapig.infinitechat.authenticationservice.data.user.updateProfile.UpdateProfileResponse;
import com.itpeppapig.infinitechat.authenticationservice.data.user.updateAvatar.UpdateAvatarResponse;
import com.itpeppapig.infinitechat.authenticationservice.model.User;
import com.baomidou.mybatisplus.extension.service.IService;

import javax.validation.Valid;

/**
* @author 野猪佩奇
* @description 针对表【user(用户表)】的数据库操作Service
* @createDate 2026-04-27 16:33:27
*/
public interface UserService extends IService<User> {

    default User getOnly(QueryWrapper<User> wrapper, boolean throwEx) {
        wrapper.last("limit 1");
        return this.getOne(wrapper, throwEx);
    }

    RegisterResponse register(RegisterRequest request);

    LoginResponse login(LoginRequest request);

    LoginCodeResponse loginCode(LoginCodeRequest request);

    UpdateAvatarResponse updateAvatar(String id, @Valid UpdateAvatarRequest request);

    /**
     * 更新个人资料（个性签名 / 性别）
     */
    UpdateProfileResponse updateProfile(String id, @Valid UpdateProfileRequest request);

    /**
     * 查询当前登录用户的资料（「我的」页面用）
     */
    UserInfoResponse getInfo(String id);
}
