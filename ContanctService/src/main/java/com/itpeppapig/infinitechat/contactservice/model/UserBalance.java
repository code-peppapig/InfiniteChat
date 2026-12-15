package com.itpeppapig.infinitechat.contactservice.model;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户余额表（与 MessageingService 的红包逻辑共用同一张表）
 */
@Data
@TableName("user_balance")
@Accessors(chain = true)
public class UserBalance {

    @TableId("user_id")
    private Long userId;

    @TableField("balance")
    private BigDecimal balance;

    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
