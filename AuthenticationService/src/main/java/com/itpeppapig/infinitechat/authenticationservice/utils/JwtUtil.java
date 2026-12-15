package com.itpeppapig.infinitechat.authenticationservice.utils;

import com.itpeppapig.infinitechat.authenticationservice.constants.config.ConfigEnum;
import com.itpeppapig.infinitechat.authenticationservice.constants.config.TimeOutEnum;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.Date;



public class JwtUtil {
    // 生成jwt
    private final static Duration expiration = Duration.ofHours(TimeOutEnum.JWT_TIME_OUT.getTimeOut());


    public static String generate(String userId){
        Date expiryDate = new Date(System.currentTimeMillis() + expiration.toMillis());

        return Jwts.builder()
                .setSubject(userId)
                .setIssuedAt(new Date()).setExpiration(expiryDate)
                // 原来是 ES512 + 字符串密钥，jjwt 会抛
                // "Base64-encoded key bytes may only be specified for HMAC signatures"，
                // 这里统一改成 HMAC-SHA512，与 RealTimeCommunicationService 保持一致
                .signWith(SignatureAlgorithm.HS512, ConfigEnum.TOKEN_SECRET_KEY.getValue())
                .compact();
    }

    // 解析jwt
    public static Claims parse(String token) throws JwtException {
        if (StringUtils.isEmpty(token)){
            throw new JwtException("token 为空");
        }

        // 这个Claims对象包含了许多属性，比如签发时间、过期时间以及存放的数据等
        Claims claims = null;
        // 解析失败了会抛出异常，所以我们要捕捉一下。token过期、token非法都会导致解析失败
        claims = Jwts.parser()
                .setSigningKey(ConfigEnum.TOKEN_SECRET_KEY.getValue()) // 设置秘钥
                .parseClaimsJws(token)
                .getBody();

        return claims;
    }


}
