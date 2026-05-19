-- ============================================
-- 在线网盘系统 - 完整数据库初始化脚本
-- 数据库名: rj24124060201128
-- 字符集: utf8mb4
-- 合并来源: rj24124060201128.sql + rj24124060201128_optimized.sql + migration_admin.sql
-- 版本: v3.0
-- 日期: 2026-05-19
-- ============================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ============================================
-- 1. 用户表 (user) — 最底层，被所有其他表依赖
-- ============================================
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `username` varchar(50) NOT NULL COMMENT '用户名',
  `password` varchar(255) NOT NULL COMMENT '密码(BCrypt加密)',
  `email` varchar(100) DEFAULT NULL COMMENT '邮箱',
  `phone` varchar(20) DEFAULT NULL COMMENT '手机号',
  `nickname` varchar(50) DEFAULT NULL COMMENT '昵称',
  `avatar` varchar(255) DEFAULT NULL COMMENT '头像URL',
  `storage_used` bigint NOT NULL DEFAULT 0 COMMENT '已用存储空间(字节)',
  `storage_limit` bigint NOT NULL DEFAULT 10737418240 COMMENT '存储上限(字节)，默认10GB',
  `role` varchar(20) NOT NULL DEFAULT 'USER' COMMENT '角色: USER-普通用户, ADMIN-管理员',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态: 0-禁用, 1-正常',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `last_login_time` datetime DEFAULT NULL COMMENT '最后登录时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_username`(`username` ASC) USING BTREE,
  UNIQUE INDEX `uk_email`(`email` ASC) USING BTREE,
  UNIQUE INDEX `uk_phone`(`phone` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户表' ROW_FORMAT = Dynamic;

-- ============================================
-- 2. 文件夹表 (folder)
-- ============================================
DROP TABLE IF EXISTS `folder`;
CREATE TABLE `folder` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '文件夹ID',
  `folder_name` varchar(255) NOT NULL COMMENT '文件夹名称',
  `folder_path` varchar(500) DEFAULT NULL COMMENT '完整路径',
  `parent_id` bigint NOT NULL DEFAULT 0 COMMENT '父文件夹ID，0表示根目录',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `is_starred` tinyint NOT NULL DEFAULT 0 COMMENT '是否收藏: 0-否, 1-是',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态: 0-回收站, 1-正常',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_parent_id`(`parent_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_user_parent_status`(`user_id` ASC, `parent_id` ASC, `status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  CONSTRAINT `fk_folder_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '文件夹表' ROW_FORMAT = Dynamic;

-- ============================================
-- 3. 文件表 (file)
-- ============================================
DROP TABLE IF EXISTS `file`;
CREATE TABLE `file` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '文件ID',
  `file_name` varchar(255) NOT NULL COMMENT '文件名',
  `file_path` varchar(500) NOT NULL COMMENT '服务器存储路径',
  `file_size` bigint NOT NULL COMMENT '文件大小(字节)',
  `file_ext` varchar(50) DEFAULT NULL COMMENT '文件扩展名',
  `file_md5` varchar(32) DEFAULT NULL COMMENT '文件MD5值，用于秒传',
  `file_type` varchar(20) NOT NULL DEFAULT 'other' COMMENT '类型: image/video/audio/doc/other',
  `folder_id` bigint NULL DEFAULT 0 COMMENT '所属文件夹ID，0表示根目录',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `is_starred` tinyint NOT NULL DEFAULT 0 COMMENT '是否收藏: 0-否, 1-是',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态: 0-回收站, 1-正常',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_folder_id`(`folder_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_file_type`(`file_type` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_user_folder_status`(`user_id` ASC, `folder_id` ASC, `status` ASC) USING BTREE,
  INDEX `idx_file_md5`(`file_md5` ASC) USING BTREE,
  INDEX `idx_file_md5_user`(`file_md5` ASC, `user_id` ASC) USING BTREE,
  CONSTRAINT `fk_file_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '文件表' ROW_FORMAT = Dynamic;

-- ============================================
-- 4. 回收站表 (recycle_bin)
-- ============================================
DROP TABLE IF EXISTS `recycle_bin`;
CREATE TABLE `recycle_bin` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '记录ID',
  `file_id` bigint NULL DEFAULT NULL COMMENT '文件ID',
  `folder_id` bigint NULL DEFAULT NULL COMMENT '文件夹ID',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `delete_type` tinyint NOT NULL COMMENT '删除类型: 1-文件, 2-文件夹',
  `file_name` varchar(255) DEFAULT NULL COMMENT '原名称',
  `original_path` varchar(500) DEFAULT NULL COMMENT '原存储路径',
  `file_size` bigint NULL DEFAULT 0 COMMENT '文件大小(字节)',
  `parent_folder_id` bigint NULL DEFAULT 0 COMMENT '原所属文件夹ID',
  `expire_time` datetime NOT NULL COMMENT '过期时间，30天后自动清理',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '删除时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_file_id`(`file_id` ASC) USING BTREE,
  INDEX `idx_folder_id`(`folder_id` ASC) USING BTREE,
  INDEX `idx_expire_time`(`expire_time` ASC) USING BTREE,
  INDEX `idx_user_expire`(`user_id` ASC, `expire_time` ASC) USING BTREE,
  INDEX `idx_delete_type`(`delete_type` ASC) USING BTREE,
  INDEX `idx_user_delete_type`(`user_id` ASC, `delete_type` ASC) USING BTREE,
  CONSTRAINT `fk_recycle_file` FOREIGN KEY (`file_id`) REFERENCES `file` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT,
  CONSTRAINT `fk_recycle_folder` FOREIGN KEY (`folder_id`) REFERENCES `folder` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT,
  CONSTRAINT `fk_recycle_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '回收站表' ROW_FORMAT = Dynamic;

-- ============================================
-- 5. 分享表 (share) — 已移除冗余的 file_id/folder_id，统一通过 share_item 关联
-- ============================================
DROP TABLE IF EXISTS `share`;
CREATE TABLE `share` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '分享ID',
  `share_code` varchar(20) NOT NULL COMMENT '分享码(唯一)',
  `share_type` tinyint NOT NULL DEFAULT 1 COMMENT '类型: 1-单文件, 2-文件夹, 3-批量',
  `user_id` bigint NOT NULL COMMENT '分享人用户ID',
  `password` varchar(100) DEFAULT NULL COMMENT '访问密码(BCrypt加密)，NULL表示无密码',
  `expire_time` datetime NULL DEFAULT NULL COMMENT '过期时间，NULL表示永不过期',
  `view_count` int NOT NULL DEFAULT 0 COMMENT '浏览次数',
  `download_count` int NOT NULL DEFAULT 0 COMMENT '下载次数',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态: 0-已失效, 1-有效',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_share_code`(`share_code` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_expire_time`(`expire_time` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_user_status`(`user_id` ASC, `status` ASC) USING BTREE,
  INDEX `idx_share_code_status`(`share_code` ASC, `status` ASC) USING BTREE,
  CONSTRAINT `fk_share_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '分享表' ROW_FORMAT = Dynamic;

-- ============================================
-- 6. 分享项表 (share_item)
-- ============================================
DROP TABLE IF EXISTS `share_item`;
CREATE TABLE `share_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '分享项ID',
  `share_id` bigint NOT NULL COMMENT '所属分享ID',
  `item_type` tinyint NOT NULL COMMENT '类型: 1-文件, 2-文件夹',
  `file_id` bigint NULL DEFAULT NULL COMMENT '文件ID',
  `folder_id` bigint NULL DEFAULT NULL COMMENT '文件夹ID',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_share_id`(`share_id` ASC) USING BTREE,
  INDEX `idx_file_id`(`file_id` ASC) USING BTREE,
  INDEX `idx_folder_id`(`folder_id` ASC) USING BTREE,
  CONSTRAINT `fk_share_item_file` FOREIGN KEY (`file_id`) REFERENCES `file` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `fk_share_item_folder` FOREIGN KEY (`folder_id`) REFERENCES `folder` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `fk_share_item_share` FOREIGN KEY (`share_id`) REFERENCES `share` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '分享项表' ROW_FORMAT = Dynamic;

-- ============================================
-- 7. 上传任务表 (upload_task)
-- ============================================
DROP TABLE IF EXISTS `upload_task`;
CREATE TABLE `upload_task` (
  `upload_id` varchar(64) NOT NULL COMMENT '上传任务ID(前端生成)',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `file_name` varchar(255) NOT NULL COMMENT '文件名',
  `file_size` bigint NOT NULL COMMENT '文件大小(字节)',
  `file_md5` varchar(32) NOT NULL COMMENT '文件MD5值',
  `file_ext` varchar(50) DEFAULT NULL COMMENT '文件扩展名',
  `total_chunks` int NOT NULL COMMENT '总分片数',
  `uploaded_chunks` text NULL COMMENT '已上传分片索引列表(逗号分隔)',
  `folder_id` bigint NULL DEFAULT 0 COMMENT '目标文件夹ID',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态: 0-上传中, 1-已完成, 2-已取消',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '最后更新时间',
  PRIMARY KEY (`upload_id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_user_status`(`user_id` ASC, `status` ASC) USING BTREE,
  INDEX `idx_file_md5`(`file_md5` ASC) USING BTREE,
  INDEX `idx_user_create_time`(`user_id` ASC, `create_time` DESC) USING BTREE,
  CONSTRAINT `fk_upload_task_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '上传任务表' ROW_FORMAT = Dynamic;

-- ============================================
-- 8. 视图
-- ============================================

-- 8.1 文件类型统计视图
DROP VIEW IF EXISTS `v_file_type_stats`;
CREATE VIEW `v_file_type_stats` AS
SELECT
    `file_type`,
    COUNT(*) AS `file_count`,
    SUM(`file_size`) AS `total_size`,
    ROUND(SUM(`file_size`) / 1024 / 1024, 2) AS `size_mb`,
    ROUND(AVG(`file_size`) / 1024, 2) AS `avg_size_kb`
FROM `file`
WHERE `status` = 1
GROUP BY `file_type`
ORDER BY `file_count` DESC;

-- 8.2 热门分享排行视图
DROP VIEW IF EXISTS `v_popular_shares`;
CREATE VIEW `v_popular_shares` AS
SELECT
    `s`.`id` AS `share_id`,
    `s`.`share_code`,
    `s`.`share_type`,
    `u`.`username` AS `owner`,
    `s`.`view_count`,
    `s`.`download_count`,
    (`s`.`view_count` + `s`.`download_count` * 2) AS `popularity_score`,
    `s`.`expire_time`,
    `s`.`create_time`
FROM `share` `s`
JOIN `user` `u` ON `s`.`user_id` = `u`.`id`
WHERE `s`.`status` = 1
ORDER BY `popularity_score` DESC
LIMIT 50;

-- 8.3 用户存储空间概览视图
DROP VIEW IF EXISTS `v_user_storage_overview`;
CREATE VIEW `v_user_storage_overview` AS
SELECT
    `u`.`id` AS `user_id`,
    `u`.`username`,
    `u`.`storage_used`,
    `u`.`storage_limit`,
    ROUND(`u`.`storage_used` / `u`.`storage_limit` * 100, 2) AS `usage_percent`,
    `u`.`storage_limit` - `u`.`storage_used` AS `storage_available`,
    COUNT(DISTINCT `f`.`id`) AS `total_files`,
    COUNT(DISTINCT `fd`.`id`) AS `total_folders`
FROM `user` `u`
LEFT JOIN `file` `f` ON `u`.`id` = `f`.`user_id` AND `f`.`status` = 1
LEFT JOIN `folder` `fd` ON `u`.`id` = `fd`.`user_id` AND `fd`.`status` = 1
GROUP BY `u`.`id`, `u`.`username`, `u`.`storage_used`, `u`.`storage_limit`;

-- ============================================
-- 9. 存储过程
-- ============================================

-- 9.1 获取用户存储空间使用情况
DROP PROCEDURE IF EXISTS `sp_get_user_storage_info`;
DELIMITER ;;
CREATE PROCEDURE `sp_get_user_storage_info`(IN p_user_id BIGINT)
BEGIN
    SELECT
        `username`,
        `storage_used`,
        `storage_limit`,
        ROUND(`storage_used` / `storage_limit` * 100, 2) AS `usage_percent`,
        `storage_limit` - `storage_used` AS `storage_available`,
        ROUND(`storage_used` / 1024 / 1024 / 1024, 2) AS `used_gb`,
        ROUND(`storage_limit` / 1024 / 1024 / 1024, 2) AS `limit_gb`
    FROM `user`
    WHERE `id` = p_user_id;
END
;;
DELIMITER ;

-- 9.2 获取用户文件统计
DROP PROCEDURE IF EXISTS `sp_get_user_file_stats`;
DELIMITER ;;
CREATE PROCEDURE `sp_get_user_file_stats`(IN p_user_id BIGINT)
BEGIN
    SELECT
        `file_type`,
        COUNT(*) AS `type_count`,
        SUM(CASE WHEN `status` = 1 THEN 1 ELSE 0 END) AS `active_count`,
        SUM(CASE WHEN `status` = 0 THEN 1 ELSE 0 END) AS `deleted_count`,
        SUM(`file_size`) AS `type_total_size`,
        ROUND(SUM(`file_size`) / 1024 / 1024, 2) AS `type_size_mb`
    FROM `file`
    WHERE `user_id` = p_user_id
    GROUP BY `file_type`
    ORDER BY `type_count` DESC;
END
;;
DELIMITER ;

-- 9.3 获取用户分享统计
DROP PROCEDURE IF EXISTS `sp_get_user_share_stats`;
DELIMITER ;;
CREATE PROCEDURE `sp_get_user_share_stats`(IN p_user_id BIGINT)
BEGIN
    SELECT
        COUNT(*) AS `total_shares`,
        SUM(CASE WHEN `status` = 1 THEN 1 ELSE 0 END) AS `active_shares`,
        SUM(CASE WHEN `status` = 0 THEN 1 ELSE 0 END) AS `expired_shares`,
        SUM(`view_count`) AS `total_views`,
        SUM(`download_count`) AS `total_downloads`,
        ROUND(AVG(`view_count`), 2) AS `avg_views`,
        ROUND(AVG(`download_count`), 2) AS `avg_downloads`
    FROM `share`
    WHERE `user_id` = p_user_id;
END
;;
DELIMITER ;

-- ============================================
-- 10. 初始化管理员账号
-- 默认: admin / 1234556 (首次登录后请立即修改密码)
-- ============================================
INSERT INTO `user` (`username`, `password`, `nickname`, `role`, `storage_limit`, `status`)
VALUES ('admin', '$10$FBZlJsmohvUdC1p5GjkTh.Vqnl7RR5z9rp8kPDhSK08F9tNwnBspy', '系统管理员', 'ADMIN', 10737418240, 1);

SET FOREIGN_KEY_CHECKS = 1;

SELECT '✅ 数据库初始化完成 (v3.0, 含管理员模块)' AS status;
