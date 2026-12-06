-- 修复历史因 schema.sql 未指定 SET NAMES utf8mb4 导致的 cards / calculators 名称乱码（幂等可重复执行）
SET NAMES utf8mb4;
USE cost_sharing_db;

UPDATE cards
SET name = '李子的分账计算器', description = '分账让生活更简单', avatar = '🍐'
WHERE type = 'lizi' AND (name LIKE 'æ%' OR name LIKE '%åˆ†%');

UPDATE cards
SET name = '鸽子的分账计算器', description = '记录每一份美好小账单', avatar = '🕊️'
WHERE type = 'gezi' AND (name LIKE 'é%' OR name LIKE '%åˆ†%');

UPDATE calculators
SET name = '李子的分账计算器', description = '分账让生活更简单', avatar = '🍐'
WHERE legacy_key = 'lizi' AND (name LIKE 'æ%' OR name LIKE '%åˆ†%');

UPDATE calculators
SET name = '鸽子的分账计算器', description = '记录每一份美好小账单', avatar = '🕊️'
WHERE legacy_key = 'gezi' AND (name LIKE 'é%' OR name LIKE '%åˆ†%');
