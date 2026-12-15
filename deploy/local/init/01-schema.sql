-- ============================================================
-- InfiniteChat 初始化表结构
-- 依据各服务 model 目录下的实体类（@TableName / @TableId / @TableField）反推
-- 首次启动 MySQL 容器时自动执行
-- ============================================================

CREATE DATABASE IF NOT EXISTS `InfiniteChat`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_general_ci;

USE `InfiniteChat`;

-- ------------------------------------------------------------
-- 用户表（AuthenticationService / ContactService / MessageingService / MomentService 共用）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user` (
  `user_id`    BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID（雪花算法，代码以字符串写入）',
  `user_name`  VARCHAR(64)  NOT NULL DEFAULT ''       COMMENT '用户昵称',
  `password`   VARCHAR(64)  NOT NULL DEFAULT ''       COMMENT '密码（MD5）',
  `email`      VARCHAR(128)          DEFAULT NULL     COMMENT '邮箱',
  `phone`      VARCHAR(32)           DEFAULT NULL     COMMENT '手机号',
  `avatar`     VARCHAR(512)          DEFAULT NULL     COMMENT '头像地址',
  `signature`  VARCHAR(255)          DEFAULT NULL     COMMENT '个性签名',
  `gender`     TINYINT               DEFAULT 2        COMMENT '0男 1女 2保密',
  `status`     TINYINT               DEFAULT 1        COMMENT '1正常 2封禁 3注销',
  `created_at` DATETIME              DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME              DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`user_id`),
  KEY `idx_user_name` (`user_name`),
  KEY `idx_email` (`email`),
  KEY `idx_phone` (`phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- ------------------------------------------------------------
-- 好友关系
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `friend` (
  `id`         BIGINT  NOT NULL AUTO_INCREMENT,
  `user_id`    BIGINT  NOT NULL COMMENT '用户ID',
  `friend_id`  BIGINT  NOT NULL COMMENT '好友ID',
  `status`     TINYINT DEFAULT 1 COMMENT '1正常 0删除',
  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_friend` (`user_id`, `friend_id`),
  KEY `idx_friend_id` (`friend_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='好友关系表';

-- ------------------------------------------------------------
-- 好友申请
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `apply_friend` (
  `id`         BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`    BIGINT       NOT NULL COMMENT '申请方',
  `target_id`  BIGINT       NOT NULL COMMENT '被申请方',
  `msg`        VARCHAR(255)          DEFAULT NULL COMMENT '验证消息',
  `status`     TINYINT               DEFAULT 0 COMMENT '0待处理 1同意 2拒绝',
  `created_at` DATETIME              DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME              DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_target_status` (`target_id`, `status`),
  KEY `idx_user_target` (`user_id`, `target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='好友申请表';

-- ------------------------------------------------------------
-- 会话（单聊 / 群聊）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `session` (
  `id`         BIGINT       NOT NULL AUTO_INCREMENT,
  `name`       VARCHAR(128)          DEFAULT NULL COMMENT '会话/群名称',
  `type`       TINYINT               DEFAULT 0 COMMENT '0单聊 1群聊',
  `status`     TINYINT               DEFAULT 1,
  `created_at` DATETIME              DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME              DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会话表';

-- ------------------------------------------------------------
-- 用户与会话关系
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user_session` (
  `id`         BIGINT  NOT NULL AUTO_INCREMENT,
  `user_id`    BIGINT  NOT NULL,
  `session_id` BIGINT  NOT NULL,
  `role`       TINYINT DEFAULT 0 COMMENT '0成员 1群主',
  `status`     TINYINT DEFAULT 1,
  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_session` (`user_id`, `session_id`),
  KEY `idx_session_id` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户会话关系表';

-- ------------------------------------------------------------
-- 消息
-- 注意：MessageMapper.xml 里的 resultMap 引用了 message_uuid / reply_uuid，
-- 那是 MyBatis-Plus 生成器的残留，实际以实体注解为准（message_id / reply_id）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `message` (
  `message_id`   BIGINT      NOT NULL COMMENT '消息ID（雪花）',
  `sender_id`    BIGINT      NOT NULL COMMENT '发送者',
  `session_id`   BIGINT      NOT NULL COMMENT '会话ID',
  `type`         TINYINT              DEFAULT 0 COMMENT '消息类型',
  `content`      TEXT                 DEFAULT NULL COMMENT '消息内容',
  `reply_id`     BIGINT               DEFAULT NULL COMMENT '回复的消息ID',
  `session_type` TINYINT              DEFAULT 0 COMMENT '0单聊 1群聊',
  `created_at`   DATETIME             DEFAULT CURRENT_TIMESTAMP,
  `updated_at`   DATETIME             DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`message_id`),
  KEY `idx_session_time` (`session_id`, `created_at`),
  KEY `idx_sender` (`sender_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='消息表';

-- ------------------------------------------------------------
-- 用户余额
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user_balance` (
  `user_id`    BIGINT        NOT NULL,
  `balance`    DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  `updated_at` DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户余额表';

-- ------------------------------------------------------------
-- 余额流水
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `balance_log` (
  `balance_log_id` BIGINT        NOT NULL AUTO_INCREMENT,
  `user_id`        BIGINT        NOT NULL,
  `amount`         DECIMAL(12,2) NOT NULL,
  `type`           TINYINT                DEFAULT 0 COMMENT '流水类型',
  `related_id`     BIGINT                 DEFAULT NULL COMMENT '关联业务ID',
  `created_at`     DATETIME               DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`balance_log_id`),
  KEY `idx_user_time` (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='余额流水表';

-- ------------------------------------------------------------
-- 红包
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `red_packet` (
  `red_packet_id`            BIGINT        NOT NULL COMMENT '红包ID（雪花）',
  `sender_id`                BIGINT        NOT NULL,
  `session_id`               BIGINT        NOT NULL,
  `red_packet_wrapper_text`  VARCHAR(255)           DEFAULT NULL COMMENT '祝福语',
  `red_packet_type`          TINYINT                DEFAULT 0 COMMENT '0随机 1普通',
  `total_amount`             DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  `total_count`              INT           NOT NULL DEFAULT 0,
  `remaining_amount`         DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  `remaining_count`          INT           NOT NULL DEFAULT 0,
  `status`                   TINYINT                DEFAULT 0 COMMENT '红包状态',
  `created_at`               DATETIME               DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`red_packet_id`),
  KEY `idx_session` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='红包表';

-- ------------------------------------------------------------
-- 红包领取记录
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `red_packet_receive` (
  `red_packet_receive_id` BIGINT        NOT NULL AUTO_INCREMENT,
  `red_packet_id`         BIGINT        NOT NULL,
  `receiver_id`           BIGINT        NOT NULL,
  `amount`                DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  `received_at`           DATETIME               DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`red_packet_receive_id`),
  UNIQUE KEY `uk_packet_receiver` (`red_packet_id`, `receiver_id`),
  KEY `idx_receiver` (`receiver_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='红包领取记录表';

-- ------------------------------------------------------------
-- 朋友圈（MomentService 使用 create_time / update_time / delete_time 命名）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `moment` (
  `moment_id`   BIGINT      NOT NULL COMMENT '朋友圈ID（雪花）',
  `user_id`     BIGINT      NOT NULL,
  `text`        TEXT                 DEFAULT NULL,
  `media_url`   VARCHAR(512)         DEFAULT NULL,
  `create_time` DATETIME             DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME             DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_time` DATETIME             DEFAULT NULL,
  PRIMARY KEY (`moment_id`),
  KEY `idx_user_time` (`user_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='朋友圈表';

CREATE TABLE IF NOT EXISTS `moment_comment` (
  `comment_id`        BIGINT       NOT NULL,
  `moment_id`         BIGINT       NOT NULL,
  `user_id`           BIGINT       NOT NULL,
  `parent_comment_id` BIGINT                DEFAULT NULL,
  `comment`           VARCHAR(1000)         DEFAULT NULL,
  `create_time`       DATETIME              DEFAULT CURRENT_TIMESTAMP,
  `update_time`       DATETIME              DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_delete`         TINYINT               DEFAULT 0,
  PRIMARY KEY (`comment_id`),
  KEY `idx_moment` (`moment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='朋友圈评论表';

CREATE TABLE IF NOT EXISTS `moment_like` (
  `like_id`     BIGINT   NOT NULL,
  `moment_id`   BIGINT   NOT NULL,
  `user_id`     BIGINT   NOT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_delete`   TINYINT  DEFAULT 0,
  PRIMARY KEY (`like_id`),
  UNIQUE KEY `uk_moment_user` (`moment_id`, `user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='朋友圈点赞表';
