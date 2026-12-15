package com.itpeppapig.infinitechat.authenticationservice.service.impl;

import lombok.extern.slf4j.Slf4j;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Snowflake;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.itpeppapig.infinitechat.authenticationservice.constants.user.ErrorEnum;
import com.itpeppapig.infinitechat.authenticationservice.constants.user.RegisterConstant;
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
import com.itpeppapig.infinitechat.authenticationservice.exception.CodeException;
import com.itpeppapig.infinitechat.authenticationservice.exception.DatabaseException;
import com.itpeppapig.infinitechat.authenticationservice.exception.UserException;
import com.itpeppapig.infinitechat.authenticationservice.model.User;
import com.itpeppapig.infinitechat.authenticationservice.model.UserBalance;
import com.itpeppapig.infinitechat.authenticationservice.service.UserService;
import com.itpeppapig.infinitechat.authenticationservice.mapper.UserBalanceMapper;
import com.itpeppapig.infinitechat.authenticationservice.mapper.UserMapper;
import com.itpeppapig.infinitechat.authenticationservice.utils.JwtUtil;
import com.itpeppapig.infinitechat.authenticationservice.utils.NickNameGeneratorUtil;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
* @author 野猪佩奇
* @description 针对表【user(用户表)】的数据库操作Service实现
* @createDate 2026-04-27 16:33:27
*/
@Slf4j
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService{


    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private UserBalanceMapper userBalanceMapper;

    /**
     * 下发给前端的 Netty(WebSocket) 地址，前端登录后直接拿它建连接
     */
    @Value("${netty.public-url:ws://localhost:9999/api/v1/netty}")
    private String nettyPublicUrl;

    @Override
    public RegisterResponse register(RegisterRequest request) {
        String phone = normalize(request.getPhone());
        String email = normalize(request.getEmail());
        checkAccount(phone, email);
        String password = request.getPassword();

        // 手机号或邮箱都可以作为账号，验证码也按账号存
        String account = phone != null ? phone : email;
        String accountColumn = phone != null ? "phone" : "email";

        if (isRegister(accountColumn, account)) {
            throw new UserException(ErrorEnum.REGISTER_ERROR);
        }

        String redisCode = redisTemplate.opsForValue().get(RegisterConstant.REGISTER_CODE + account);
        if (redisCode == null || !redisCode.equals(request.getCode())) {
            throw new CodeException(ErrorEnum.CODE_ERROR);
        }

        Snowflake snowflake = IdUtil.getSnowflake(1, 1);
        String encryptedPassword = DigestUtils.md5DigestAsHex(password.getBytes());

        User user = new User()
                .setUserId(String.valueOf(snowflake.nextId()))
                .setPassword(encryptedPassword)
                .setUserName(NickNameGeneratorUtil.generateNickName());
        // 用手机号注册就不写邮箱，反之亦然
        if (phone != null) {
            user.setPhone(phone);
        }
        if (email != null) {
            user.setEmail(email);
        }

        boolean isUserSave = this.save(user);
        if (!isUserSave) {
            throw new DatabaseException("数据库异常, 保存用户信息失败");
        }

        // 初始化余额记录：没有这条记录，新账号领红包会报「用户余额信息不存在」
        try {
            userBalanceMapper.insert(new UserBalance()
                    .setUserId(Long.valueOf(user.getUserId()))
                    .setBalance(BigDecimal.ZERO)
                    .setUpdatedAt(LocalDateTime.now()));
        } catch (Exception e) {
            // 余额建失败不影响注册本身，领红包时那边也会兜底补建
            log.warn("初始化用户余额失败 userId={}: {}", user.getUserId(), e.getMessage());
        }

        return new RegisterResponse().setPhone(phone).setEmail(email);
    }

    private boolean isRegister(String column, String account) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(column, account);

        long count = this.count(queryWrapper);

        return count > 0;
    }

    /**
     * 手机号与邮箱二选一：都为空无法定位账号，都填则不知道拿哪个去校验验证码
     */
    private void checkAccount(String phone, String email) {
        if (phone == null && email == null) {
            throw new UserException(ErrorEnum.PARAM_ERROR);
        }
        if (phone != null && email != null) {
            throw new UserException(ErrorEnum.PHONE_OR_EMAIL_ONLY);
        }
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        String phone = normalize(request.getPhone());
        String email = normalize(request.getEmail());
        checkAccount(phone, email);

        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(phone != null ? "phone" : "email", phone != null ? phone : email);

        User user = this.getOnly(queryWrapper, true);
        String password = DigestUtils.md5DigestAsHex(request.getPassword().getBytes());
        if (user == null || !password.equals(user.getPassword())) {
            throw new UserException(ErrorEnum.LOGIN_ERROR);
        }

        LoginResponse response = new LoginResponse();
        BeanUtils.copyProperties(user, response);
        response.setUserId(user.getUserId().toString());
        // 前端 store 用 nickname/username，直接用后端字段名会拿到 undefined
        response.setNickname(user.getUserName());
        // 用哪个账号登录就回哪个，邮箱注册的账号 phone 是空的
        response.setUserAccount(phone != null ? user.getPhone() : user.getEmail());
        response.setNettyUrl(nettyPublicUrl);

        String token = JwtUtil.generate(String.valueOf(user.getUserId()));
        response.setToken(token);

        return response;
    }

    @Override
    public LoginCodeResponse loginCode(LoginCodeRequest request) {
        // 前端验证码登录传的是 phone，这里优先用手机号，同时兼容原来的 email 方式
        boolean byPhone = request.getPhone() != null && !request.getPhone().isEmpty();
        String account = byPhone ? request.getPhone() : request.getEmail();

        // 先去redis里面那验证码
        String redisCode = redisTemplate.opsForValue().get(RegisterConstant.REGISTER_CODE + account);

        // 判断用户的验证码和redis里面的验证码是否一致
        // 如果不一致，就返回错误
        if (redisCode == null || !redisCode.equals(request.getCode())) {
            throw new CodeException(ErrorEnum.CODE_ERROR);
        }

        // 拿到验证码之后还要去数据库里面查, 是否有这个用户
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(byPhone ? "phone" : "email", account);
        User user = this.getOnly(queryWrapper, true);
        if (user == null) {
            throw new UserException(ErrorEnum.LOGIN_ERROR);
        }

        // 如果都正确, 返回登录成功
        LoginCodeResponse response = new LoginCodeResponse();
        BeanUtils.copyProperties(user, response);
        response.setUserId(user.getUserId().toString());
        response.setNickname(user.getUserName());
        // 邮箱登录时 phone 为空，回显要跟着账号类型走
        response.setUserAccount(byPhone ? user.getPhone() : user.getEmail());
        response.setNettyUrl(nettyPublicUrl);

        String token = JwtUtil.generate(response.getUserId());
        response.setToken(token);

        return response;
    }

    @Override
    public UserInfoResponse getInfo(String id) {
        User user = this.getById(id);
        if (user == null) {
            throw new UserException(ErrorEnum.NO_USER_ERROR);
        }

        UserInfoResponse response = new UserInfoResponse();
        BeanUtil.copyProperties(user, response);
        response.setUserId(user.getUserId());
        response.setNickname(user.getUserName());
        // 手机号注册的账号没有邮箱，邮箱注册的没有手机号，
        // account 统一取有值的那个，前端直接展示即可
        String account = user.getPhone() != null && !user.getPhone().trim().isEmpty()
                ? user.getPhone()
                : user.getEmail();
        response.setAccount(account);

        return response;
    }

    @Override
    public UpdateAvatarResponse updateAvatar(String id, UpdateAvatarRequest request) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("user_id", Long.valueOf(id));
        User user = this.getOnly(queryWrapper, true);
        if (user == null) {
            throw new UserException(ErrorEnum.NO_USER_ERROR);
        }

        user.setAvatar(request.avatarUrl);
        boolean isUpdate = this.updateById(user);
        if (!isUpdate) {
            throw new DatabaseException(ErrorEnum.UPDATE_AVATAR_ERROR);
        }

        UpdateAvatarResponse response = new UpdateAvatarResponse();
        BeanUtil.copyProperties(user, response);

        return response;
    }

    /**
     * 更新个人资料（个性签名 / 性别）。
     * <p>
     * 只更新请求里传了的字段，没传的保持原样。
     */
    @Override
    public UpdateProfileResponse updateProfile(String id, UpdateProfileRequest request) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("user_id", Long.valueOf(id));
        User user = this.getOnly(queryWrapper, true);
        if (user == null) {
            throw new UserException(ErrorEnum.NO_USER_ERROR);
        }

        if (request.getSignature() != null) {
            user.setSignature(request.getSignature().trim());
        }
        if (request.getGender() != null) {
            user.setGender(request.getGender());
        }

        if (!this.updateById(user)) {
            throw new DatabaseException(ErrorEnum.UPDATE_AVATAR_ERROR);
        }

        return new UpdateProfileResponse()
                .setUserId(String.valueOf(user.getUserId()))
                .setSignature(user.getSignature())
                .setGender(user.getGender());
    }
}




