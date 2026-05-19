-- ============================================
-- 管理员模块 - 数据库迁移脚本
-- 适用于已有数据库，添加 role 列和默认管理员
-- ============================================

-- 1. 添加 role 列（通过预处理语句实现 IF NOT EXISTS）
--    先检查列是否存在，不存在则执行 ALTER TABLE
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'user'
      AND COLUMN_NAME = 'role'
);

SET @sql = IF(@col_exists = 0,
    'ALTER TABLE `user` ADD COLUMN `role` VARCHAR(20) NOT NULL DEFAULT ''USER'' COMMENT ''角色: USER-普通用户, ADMIN-管理员'' AFTER `storage_limit`',
    'SELECT ''Column role already exists, skipping.'' AS info');

PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2. 创建默认管理员账号（密码: admin123，BCrypt加密）
INSERT INTO `user` (`username`, `password`, `nickname`, `role`, `storage_limit`, `status`)
VALUES ('admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', '系统管理员', 'ADMIN', 10737418240, 1)
ON DUPLICATE KEY UPDATE `role` = 'ADMIN';

SELECT '管理员模块迁移完成' AS result;
