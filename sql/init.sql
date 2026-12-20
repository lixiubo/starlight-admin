-- 全局时间口径：UTC+0
-- 会话时区设为 UTC，CURRENT_TIMESTAMP / NOW() 等数据库时间函数均按 UTC 计算。
SET time_zone = '+00:00';

CREATE DATABASE IF NOT EXISTS starlight_admin DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE starlight_admin;

CREATE TABLE IF NOT EXISTS `ossImage` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `username`    VARCHAR(64)  NOT NULL COMMENT '用户名',
    `email`      VARCHAR(128) DEFAULT NULL COMMENT '邮箱',
    `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 1正常 0禁用',
    `create_time` DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC+0）',
    `update_time` DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC+0）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

INSERT INTO `ossImage` (username, email, status) VALUES
('alice', 'alice@example.com', 1),
('bob',   'bob@example.com',   1);
