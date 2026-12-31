-- 积分 Mapper 采用 MySQL 的 ON DUPLICATE KEY UPDATE。
SET MODE MySQL;
CREATE TABLE db_account_points (account_id INT PRIMARY KEY, total_points INT NOT NULL);
CREATE TABLE db_group_task_finish (
    id INT AUTO_INCREMENT PRIMARY KEY, group_id INT, task_id INT, account_id INT,
    completed_at TIMESTAMP, points_awarded INT, UNIQUE (task_id, account_id)
);
CREATE TABLE db_study_group (
    id INT PRIMARY KEY, name VARCHAR(64), owner_id INT, invite_code VARCHAR(16),
    public_visible BOOLEAN, join_approval BOOLEAN, created_at TIMESTAMP
);
CREATE TABLE db_study_group_member (
    id INT PRIMARY KEY, group_id INT, account_id INT, role VARCHAR(16), joined_at TIMESTAMP
);
CREATE TABLE db_study_group_message (
    id INT PRIMARY KEY, group_id INT, account_id INT, type VARCHAR(16), title VARCHAR(64),
    content VARCHAR(128), due_at TIMESTAMP, created_at TIMESTAMP
);
CREATE TABLE db_group_task_item (
    id INT PRIMARY KEY, group_id INT, message_id INT, item_type VARCHAR(16), ref_id INT,
    source VARCHAR(16), pass_score INT, title VARCHAR(64), sort_order INT
);
CREATE TABLE db_group_task_progress (id INT PRIMARY KEY, item_id INT, account_id INT, completed_at TIMESTAMP);
CREATE TABLE db_group_member_visit (id INT PRIMARY KEY, group_id INT, account_id INT, last_visit_at TIMESTAMP);

INSERT INTO db_study_group (id, name, owner_id) VALUES (10, '测试组', 1);
INSERT INTO db_study_group_member VALUES (1, 10, 2, 'member', '2026-10-01 09:00:00');
INSERT INTO db_study_group_message (id, group_id, account_id, type, title, created_at)
    VALUES (5, 10, 1, 'task', '本周任务', '2026-10-01 10:00:00');
INSERT INTO db_group_task_item (id, group_id, message_id, item_type) VALUES (7, 10, 5, 'text');
INSERT INTO db_group_task_progress VALUES (1, 7, 2, '2026-10-01 11:00:00');
INSERT INTO db_account_points VALUES (2, 10);
