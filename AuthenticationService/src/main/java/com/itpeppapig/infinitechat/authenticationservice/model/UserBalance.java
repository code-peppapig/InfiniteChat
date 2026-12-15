package com.itpeppapig.infinitechat.authenticationservice.model;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户余额表。
 * <p>
 * 注册时就要建一条 0 余额的记录：不然新账号去领红包会报「用户余额信息不存在」。
 */
@Data
@TableName("user_balance")
@Accessors(chain = true)
public class UserBalance {

    @TableId("user_id")
    private Long userId;

    private BigDecimal balance;

    private LocalDateTime updatedAt;
}
