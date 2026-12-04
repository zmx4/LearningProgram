-- 小组公开可见与加入审核：两个开关都由组长控制，默认保持原有「私有 + 免审核」行为
--
-- 背景：公开小组出现在 GET /api/groups/discover 列表里，登录用户可直接申请加入；
--       开启加入审核后，邀请码与公开申请都先落一条 pending 申请，组长同意后才写入成员表。
-- 执行：mysql -u <user> -p learning < scripts/migrations/2026-12-04-group-visibility-approval.sql
-- 注意：新库直接导入 scripts/learning.sql 即可，本脚本只用于已有库升级。

ALTER TABLE `db_study_group`
  ADD COLUMN `public_visible` tinyint(1) NOT NULL DEFAULT 0
    COMMENT '是否公开可见：1 出现在公开小组列表，可被搜索与申请加入' AFTER `invite_code`,
  ADD COLUMN `join_approval` tinyint(1) NOT NULL DEFAULT 0
    COMMENT '加入是否需要组长审核：1 邀请码与公开申请都先待审批' AFTER `public_visible`,
  ADD KEY `idx_study_group_public` (`public_visible`,`created_at`);

CREATE TABLE `db_study_group_join_request` (
  `id` int(11) NOT NULL AUTO_INCREMENT COMMENT '主键',
  `group_id` int(11) NOT NULL COMMENT '小组 ID',
  `account_id` int(11) NOT NULL COMMENT '申请人账号',
  `status` varchar(10) NOT NULL COMMENT '状态：pending / approved / rejected',
  `created_at` datetime NOT NULL COMMENT '申请时间',
  `decided_at` datetime DEFAULT NULL COMMENT '处理时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_study_group_join_request` (`group_id`,`account_id`),
  KEY `idx_study_group_join_request_account` (`account_id`),
  CONSTRAINT `fk_study_group_join_request_group` FOREIGN KEY (`group_id`) REFERENCES `db_study_group` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='入组申请，每人每组一行，重新申请时重置为 pending';
