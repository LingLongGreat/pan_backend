/*
 Navicat Premium Dump SQL

 Source Server         : pan项目数据库
 Source Server Type    : MySQL
 Source Server Version : 80045 (8.0.45)
 Source Host           : localhost:3306
 Source Schema         : rj24124060201128

 Target Server Type    : MySQL
 Target Server Version : 80045 (8.0.45)
 File Encoding         : 65001

 Date: 08/05/2026 00:08:33
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for file
-- ----------------------------
DROP TABLE IF EXISTS `file`;
CREATE TABLE `file`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '文件ID，主键',
  `file_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '文件名',
  `file_path` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '服务器存储路径',
  `file_size` bigint NOT NULL COMMENT '文件大小(字节)',
  `file_ext` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '文件扩展名，如 jpg, pdf, mp4',
  `file_md5` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '文件MD5值，用于秒传和去重',
  `file_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'other' COMMENT '文件类型: image/video/audio/doc/other',
  `folder_id` bigint NULL DEFAULT 0 COMMENT '所属文件夹ID，0表示根目录',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `is_starred` tinyint NOT NULL DEFAULT 0 COMMENT '是否收藏: 0-否, 1-是',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态: 0-已删除(回收站), 1-正常',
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
) ENGINE = InnoDB AUTO_INCREMENT = 78 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '文件表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for folder
-- ----------------------------
DROP TABLE IF EXISTS `folder`;
CREATE TABLE `folder`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '文件夹ID，主键',
  `folder_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '文件夹名称',
  `folder_path` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '完整路径，如 /root/子文件夹/孙文件夹',
  `parent_id` bigint NOT NULL DEFAULT 0 COMMENT '父文件夹ID，0表示根目录',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `is_starred` tinyint NOT NULL DEFAULT 0 COMMENT '是否收藏: 0-否, 1-是',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态: 0-已删除(回收站), 1-正常',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_parent_id`(`parent_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_user_parent_status`(`user_id` ASC, `parent_id` ASC, `status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  CONSTRAINT `fk_folder_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 7029 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '文件夹表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for recycle_bin
-- ----------------------------
DROP TABLE IF EXISTS `recycle_bin`;
CREATE TABLE `recycle_bin`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '记录ID，主键',
  `file_id` bigint NULL DEFAULT NULL COMMENT '文件ID(删除文件时记录)',
  `folder_id` bigint NULL DEFAULT NULL COMMENT '文件夹ID(删除文件夹时记录)',
  `user_id` bigint NOT NULL COMMENT '所属用户ID',
  `delete_type` tinyint NOT NULL COMMENT '删除类型: 1-文件, 2-文件夹',
  `file_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '文件/文件夹原名称',
  `original_path` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '原存储路径',
  `file_size` bigint NULL DEFAULT 0 COMMENT '文件大小(字节)，文件夹时为0或计算子文件总大小',
  `parent_folder_id` bigint NULL DEFAULT 0 COMMENT '原所属文件夹ID，用于恢复定位',
  `expire_time` datetime NOT NULL COMMENT '过期删除时间，默认30天后自动清理',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '删除时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_file_id`(`file_id` ASC) USING BTREE,
  INDEX `idx_folder_id`(`folder_id` ASC) USING BTREE,
  INDEX `idx_expire_time`(`expire_time` ASC) USING BTREE,
  INDEX `idx_user_expire`(`user_id` ASC, `expire_time` ASC) USING BTREE,
  INDEX `idx_delete_type`(`delete_type` ASC) USING BTREE,
  CONSTRAINT `fk_recycle_file` FOREIGN KEY (`file_id`) REFERENCES `file` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT,
  CONSTRAINT `fk_recycle_folder` FOREIGN KEY (`folder_id`) REFERENCES `folder` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT,
  CONSTRAINT `fk_recycle_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 61 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '回收站表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for share
-- ----------------------------
DROP TABLE IF EXISTS `share`;
CREATE TABLE `share`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '分享ID，主键',
  `share_code` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '分享码(唯一)，用于访问分享链接',
  `share_type` tinyint NOT NULL DEFAULT 1 COMMENT '分享类型: 1-单文件, 2-文件夹, 3-批量文件',
  `file_id` bigint NULL DEFAULT NULL COMMENT '分享的文件ID(单文件分享时使用)',
  `folder_id` bigint NULL DEFAULT NULL COMMENT '分享的文件夹ID(文件夹分享时使用)',
  `user_id` bigint NOT NULL COMMENT '分享人用户ID',
  `password` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '访问密码(BCrypt加密)，NULL表示无需密码',
  `expire_time` datetime NULL DEFAULT NULL COMMENT '过期时间，NULL表示永不过期',
  `view_count` int NOT NULL DEFAULT 0 COMMENT '浏览次数',
  `download_count` int NOT NULL DEFAULT 0 COMMENT '下载次数',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态: 0-已失效, 1-有效',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_share_code`(`share_code` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_file_id`(`file_id` ASC) USING BTREE,
  INDEX `idx_folder_id`(`folder_id` ASC) USING BTREE,
  INDEX `idx_expire_time`(`expire_time` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_user_status`(`user_id` ASC, `status` ASC) USING BTREE,
  CONSTRAINT `fk_share_file` FOREIGN KEY (`file_id`) REFERENCES `file` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT,
  CONSTRAINT `fk_share_folder` FOREIGN KEY (`folder_id`) REFERENCES `folder` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT,
  CONSTRAINT `fk_share_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '分享表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for share_item
-- ----------------------------
DROP TABLE IF EXISTS `share_item`;
CREATE TABLE `share_item`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '分享项ID，主键',
  `share_id` bigint NOT NULL COMMENT '所属分享ID',
  `item_type` tinyint NOT NULL COMMENT '项类型: 1-文件, 2-文件夹',
  `file_id` bigint NULL DEFAULT NULL COMMENT '文件ID(文件类型时使用)',
  `folder_id` bigint NULL DEFAULT NULL COMMENT '文件夹ID(文件夹类型时使用)',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_share_id`(`share_id` ASC) USING BTREE,
  INDEX `idx_file_id`(`file_id` ASC) USING BTREE,
  INDEX `idx_folder_id`(`folder_id` ASC) USING BTREE,
  CONSTRAINT `fk_share_item_file` FOREIGN KEY (`file_id`) REFERENCES `file` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `fk_share_item_folder` FOREIGN KEY (`folder_id`) REFERENCES `folder` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `fk_share_item_share` FOREIGN KEY (`share_id`) REFERENCES `share` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '分享项表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for upload_task
-- ----------------------------
DROP TABLE IF EXISTS `upload_task`;
CREATE TABLE `upload_task`  (
  `upload_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '上传任务ID，前端生成',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `file_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '文件名',
  `file_size` bigint NOT NULL COMMENT '文件大小(字节)',
  `file_md5` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '文件MD5值，用于秒传检测',
  `file_ext` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '文件扩展名',
  `total_chunks` int NOT NULL COMMENT '总分片数',
  `uploaded_chunks` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '已上传的分片索引列表(逗号分隔)，如 0,1,2,3',
  `folder_id` bigint NULL DEFAULT 0 COMMENT '目标文件夹ID，0表示根目录',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '任务状态: 0-上传中, 1-已完成, 2-已取消',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '任务创建时间',
  `update_time` datetime NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '最后更新时间',
  PRIMARY KEY (`upload_id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_user_status`(`user_id` ASC, `status` ASC) USING BTREE,
  INDEX `idx_file_md5`(`file_md5` ASC) USING BTREE,
  CONSTRAINT `fk_upload_task_user` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '上传任务表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for user
-- ----------------------------
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '用户ID，主键',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '用户名，用于登录',
  `password` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '密码(BCrypt加密存储)',
  `email` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '邮箱地址',
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '手机号码',
  `nickname` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '用户昵称',
  `avatar` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '头像URL地址',
  `storage_used` bigint NOT NULL DEFAULT 0 COMMENT '已用存储空间(字节)，实时更新',
  `storage_limit` bigint NOT NULL DEFAULT 10737418240 COMMENT '存储空间上限(字节)，默认10GB',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '账号状态: 0-禁用, 1-正常',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '账号创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后更新时间',
  `last_login_time` datetime NULL DEFAULT NULL COMMENT '最后登录时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_username`(`username` ASC) USING BTREE,
  UNIQUE INDEX `uk_email`(`email` ASC) USING BTREE,
  UNIQUE INDEX `uk_phone`(`phone` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- View structure for v_file_type_stats
-- ----------------------------
DROP VIEW IF EXISTS `v_file_type_stats`;
CREATE ALGORITHM = UNDEFINED SQL SECURITY DEFINER VIEW `v_file_type_stats` AS select `file`.`file_type` AS `file_type`,count(0) AS `file_count`,sum(`file`.`file_size`) AS `total_size`,round(((sum(`file`.`file_size`) / 1024) / 1024),2) AS `size_mb`,round((avg(`file`.`file_size`) / 1024),2) AS `avg_size_kb` from `file` where (`file`.`status` = 1) group by `file`.`file_type` order by `file_count` desc;

-- ----------------------------
-- View structure for v_popular_shares
-- ----------------------------
DROP VIEW IF EXISTS `v_popular_shares`;
CREATE ALGORITHM = UNDEFINED SQL SECURITY DEFINER VIEW `v_popular_shares` AS select `s`.`id` AS `share_id`,`s`.`share_code` AS `share_code`,`s`.`share_type` AS `share_type`,`u`.`username` AS `owner`,`s`.`view_count` AS `view_count`,`s`.`download_count` AS `download_count`,(`s`.`view_count` + (`s`.`download_count` * 2)) AS `popularity_score`,`s`.`expire_time` AS `expire_time`,`s`.`create_time` AS `create_time` from (`share` `s` join `user` `u` on((`s`.`user_id` = `u`.`id`))) where (`s`.`status` = 1) order by `popularity_score` desc limit 50;

-- ----------------------------
-- View structure for v_user_storage_overview
-- ----------------------------
DROP VIEW IF EXISTS `v_user_storage_overview`;
CREATE ALGORITHM = UNDEFINED SQL SECURITY DEFINER VIEW `v_user_storage_overview` AS select `u`.`id` AS `user_id`,`u`.`username` AS `username`,`u`.`storage_used` AS `storage_used`,`u`.`storage_limit` AS `storage_limit`,round(((`u`.`storage_used` / `u`.`storage_limit`) * 100),2) AS `usage_percent`,(`u`.`storage_limit` - `u`.`storage_used`) AS `storage_available`,count(distinct `f`.`id`) AS `total_files`,count(distinct `fd`.`id`) AS `total_folders` from ((`user` `u` left join `file` `f` on(((`u`.`id` = `f`.`user_id`) and (`f`.`status` = 1)))) left join `folder` `fd` on(((`u`.`id` = `fd`.`user_id`) and (`fd`.`status` = 1)))) group by `u`.`id`,`u`.`username`,`u`.`storage_used`,`u`.`storage_limit`;

-- ----------------------------
-- Procedure structure for sp_get_user_file_stats
-- ----------------------------
DROP PROCEDURE IF EXISTS `sp_get_user_file_stats`;
delimiter ;;
CREATE PROCEDURE `sp_get_user_file_stats`(IN p_user_id BIGINT)
BEGIN
    SELECT
        COUNT(*) AS total_files,
        SUM(CASE WHEN f.status = 1 THEN 1 ELSE 0 END) AS active_files,
        SUM(CASE WHEN f.status = 0 THEN 1 ELSE 0 END) AS deleted_files,
        SUM(f.file_size) AS total_size,
        f.file_type,
        COUNT(*) AS type_count
    FROM `file` f
    WHERE f.user_id = p_user_id
    GROUP BY f.file_type;
END
;;
delimiter ;

-- ----------------------------
-- Procedure structure for sp_get_user_share_stats
-- ----------------------------
DROP PROCEDURE IF EXISTS `sp_get_user_share_stats`;
delimiter ;;
CREATE PROCEDURE `sp_get_user_share_stats`(IN p_user_id BIGINT)
BEGIN
    SELECT
        COUNT(*) AS total_shares,
        SUM(CASE WHEN s.status = 1 THEN 1 ELSE 0 END) AS active_shares,
        SUM(CASE WHEN s.status = 0 THEN 1 ELSE 0 END) AS expired_shares,
        SUM(s.view_count) AS total_views,
        SUM(s.download_count) AS total_downloads
    FROM `share` s
    WHERE s.user_id = p_user_id;
END
;;
delimiter ;

-- ----------------------------
-- Procedure structure for sp_get_user_storage_info
-- ----------------------------
DROP PROCEDURE IF EXISTS `sp_get_user_storage_info`;
delimiter ;;
CREATE PROCEDURE `sp_get_user_storage_info`(IN p_user_id BIGINT)
BEGIN
    SELECT
        u.username,
        u.storage_used,
        u.storage_limit,
        ROUND(u.storage_used / u.storage_limit * 100, 2) AS usage_percent,
        (u.storage_limit - u.storage_used) AS storage_available
    FROM `user` u
    WHERE u.id = p_user_id;
END
;;
delimiter ;

SET FOREIGN_KEY_CHECKS = 1;
