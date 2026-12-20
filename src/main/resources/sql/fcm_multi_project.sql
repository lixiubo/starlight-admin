-- ============================================================================
-- 2026-12-17  FCM 多项目支持：建表 + 存量包归属初始化
--
-- 背景：Firebase 单个项目最多 30 个 app（包），马甲包超过后必须新开项目。
--       本项目原来只有一把密钥、一个 FirebaseApp，所有包都在同一个项目里。
--       改造后：一个项目 = 一把服务端密钥 = 一个 FirebaseMessaging 实例，
--              一个项目下最多 27 个包（留 3 个余量给 iOS/Web/测试包），
--              包与项目的归属由 fcm_app_project 维护。
--
-- 执行顺序：1 建表 → 2 存量包登记到 default → 3 校验
-- 时间口径：UTC+0，与现网一致
-- ============================================================================

SET time_zone = '+00:00';
USE starlight_admin;


-- ---------------------------------------------------------------------------
-- 1. Firebase 项目表
--    密钥不落库：加密后存 OSS，这里只存对象名和 IV
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `fcm_project` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `app_key`        VARCHAR(32)  NOT NULL COMMENT '项目标识，与 FirebaseRegistry 中的 name 一致，如 default / proj_02',
    `project_id`     VARCHAR(64)  NOT NULL DEFAULT '' COMMENT 'Firebase Project ID，从密钥文件解析',
    `secret_oss_key` VARCHAR(255) NOT NULL DEFAULT '' COMMENT '密钥密文的 OSS 对象名',
    `secret_iv`      VARCHAR(64)  NOT NULL DEFAULT '' COMMENT 'AES-GCM 的随机 IV（Base64）',
    `status`         TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    `create_by`      VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '创建人',
    `update_by`      VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '最后修改人',
    `create_time`    DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC+0）',
    `update_time`    DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC+0）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_app_key` (`app_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Firebase 项目与密钥引用';


-- ---------------------------------------------------------------------------
-- 2. 包与项目的归属
--    一个包只属于一个项目；一个项目下建议不超过 27 个包
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `fcm_app_project` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `package_name` VARCHAR(128) NOT NULL COMMENT '客户端包名',
    `fcm_project`  VARCHAR(32)  NOT NULL COMMENT '所属项目标识，对应 fcm_project.app_key',
    `status`       TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    `create_by`    VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '创建人',
    `update_by`    VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '最后修改人',
    `create_time`  DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC+0）',
    `update_time`  DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC+0）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_package` (`package_name`),
    KEY `idx_project` (`fcm_project`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='包与 Firebase 项目归属';


-- ---------------------------------------------------------------------------
-- 3. 存量包登记到 default
--    上线时先把当前 fcm_push_config 里出现过的包全部登记到 default，
--    保证改造后行为与改造前完全一致（不登记会回落 default 并打 WARN，功能不断但会刷日志）
-- ---------------------------------------------------------------------------
INSERT INTO `fcm_app_project` (package_name, fcm_project, status, create_by, update_by)
SELECT DISTINCT package_name, 'default', 1, 'migrate', 'migrate'
FROM `fcm_push_config`
WHERE is_deleted = 0
  AND package_name IS NOT NULL
  AND package_name <> ''
ON DUPLICATE KEY UPDATE fcm_project = VALUES(fcm_project), update_time = NOW();


-- ---------------------------------------------------------------------------
-- 4. 校验
--    expected_apps 为该包名在 fcm_push_config 里的配置条数，0 表示某个项目下没有任何包（需排查）
-- ---------------------------------------------------------------------------
SELECT fcm_project, COUNT(1) AS app_count
FROM fcm_app_project
WHERE status = 1
GROUP BY fcm_project;

SELECT package_name, fcm_project FROM fcm_app_project ORDER BY id;

SELECT COUNT(*) AS config_count, COUNT(DISTINCT package_name) AS package_count
FROM fcm_push_config WHERE is_deleted = 0;


-- ---------------------------------------------------------------------------
-- 回滚（只回滚数据，表可保留，服务端代码回退到旧版本后不会读这两张表）
-- ---------------------------------------------------------------------------
-- DELETE FROM fcm_app_project;
-- DELETE FROM fcm_project WHERE app_key <> 'default';
