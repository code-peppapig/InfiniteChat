package com.itpeppapig.infinitechat.authenticationservice.controller;

import com.itpeppapig.infinitechat.authenticationservice.common.Result;
import com.itpeppapig.infinitechat.authenticationservice.data.common.UploadUrl.UploadUrlRequest;
import com.itpeppapig.infinitechat.authenticationservice.data.common.UploadUrl.UploadUrlResponse;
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
import com.itpeppapig.infinitechat.authenticationservice.service.CommonService;
import com.itpeppapig.infinitechat.authenticationservice.service.UserService;
import com.itpeppapig.infinitechat.authenticationservice.utils.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/user")
public class UserController {

    @Autowired
    private UserService userService;

    @Autowired
    private CommonService commonService;

    /**
     * 前端（uni-app）调用的是 /noToken/loginPwd，这里保留原 /login 并补一个别名，
     * 两边都能用，避免再出现 404。
     */
    @PostMapping({"/login", "/noToken/loginPwd"})
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = userService.login(request);

        return Result.OK(response);
    }

    @PostMapping({"/loginCode", "/noToken/loginCode"})
    public Result<LoginCodeResponse> loginCode(@Valid @RequestBody LoginCodeRequest request) {
        LoginCodeResponse response = userService.loginCode(request);
        return Result.OK(response);
    }

    @PostMapping({"/register", "/noToken/register"})
    public Result<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) throws InterruptedException{
        RegisterResponse response = userService.register(request);

        return Result.OK(response);
    }

    /**
     * 发送验证码。本地没有接真实短信通道，验证码会写进 Redis 并打到日志里，
     * 同时放在 data 里返回，方便本地自测（生产环境应去掉 data 里的码）。
     */
    @PostMapping("/noToken/sms")
    public Result<String> sendSmsCode(@RequestBody Map<String, String> body) {
        String code = commonService.sendSmsCode(body.get("phone"));
        return Result.OK(code);
    }

    /**
     * 发送邮箱验证码。真发邮件，验证码不出现在响应里（只进收件箱）。
     */
    @PostMapping("/noToken/email")
    public Result<Boolean> sendEmailCode(@RequestBody Map<String, String> body) {
        commonService.sendEmailCode(body.get("email"));
        return Result.OK(true);
    }

    /**
     * 邮件通道是否已配置，前端据此决定「获取验证码」走邮件还是提示未开通。
     */
    @GetMapping("/noToken/mailEnabled")
    public Result<Boolean> mailEnabled() {
        return Result.OK(commonService.isMailEnabled());
    }

    /**
     * 前端退出登录会调这个接口。JWT 是无状态的，这里只需要返回成功，
     * 真正的状态清理在前端本地存储里做。
     */
    @PostMapping("/logout")
    public Result<Object> logout() {
        return Result.OK(null);
    }

    /**
     * 前端拿头像上传签名走的是 /api/v1/user/uploadUrl（不是 /common/uploadUrl）
     */
    @GetMapping("/uploadUrl")
    public Result<UploadUrlResponse> getUploadUrl(@Valid UploadUrlRequest request) throws Exception {
        return Result.OK(commonService.uploadUrl(request));
    }

    @PatchMapping("/avatar")
    public Result<UpdateAvatarResponse> updateAvatar(@Valid @RequestBody UpdateAvatarRequest request,
                                                     @RequestHeader String Authorization) throws Exception {
        String id = JwtUtil.parse(Authorization).getSubject();
        UpdateAvatarResponse response = userService.updateAvatar(id, request);

        return Result.OK(response);
    }

    /**
     * 更新个人资料（个性签名 / 性别）
     */
    @PatchMapping("/profile")
    public Result<UpdateProfileResponse> updateProfile(@Valid @RequestBody UpdateProfileRequest request,
                                                       @RequestHeader String Authorization) throws Exception {
        String id = JwtUtil.parse(Authorization).getSubject();
        UpdateProfileResponse response = userService.updateProfile(id, request);

        return Result.OK(response);
    }

    /**
     * 当前登录用户资料。「我的」页面用它展示手机号 / 邮箱、头像、昵称。
     */
    @GetMapping("/info")
    public Result<UserInfoResponse> info(@RequestHeader String Authorization) {
        String id = JwtUtil.parse(Authorization).getSubject();

        return Result.OK(userService.getInfo(id));
    }


}
