/*
 * 数据库迁移脚本：移除 share 表中的冗余字段 file_id 和 folder_id
 * 
 * 说明：
 * 1. 这些字段的数据已经存储在 share_item 表中
 * 2. 移除后可以避免数据冗余，符合数据库第三范式
 * 3. 所有相关代码已更新为从 share_item 表获取数据
 * 
 * 执行前请务必备份数据库！
 */

-- 删除外键约束（MySQL 不支持 IF EXISTS，如果外键不存在会报错，可忽略）
ALTER TABLE `share` DROP FOREIGN KEY `fk_share_file`;
ALTER TABLE `share` DROP FOREIGN KEY `fk_share_folder`;

-- 删除索引
ALTER TABLE `share` DROP INDEX `idx_file_id`;
ALTER TABLE `share` DROP INDEX `idx_folder_id`;

-- 删除冗余字段
ALTER TABLE `share` DROP COLUMN `file_id`;
ALTER TABLE `share` DROP COLUMN `folder_id`;

-- 验证修改结果
DESCRIBE `share`;
