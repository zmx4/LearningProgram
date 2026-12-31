-- 只建通知测试所需的表。账号 7 和 8 各有未读通知，账号 9 没有通知。
CREATE TABLE db_notification (
    id INT PRIMARY KEY,
    account_id INT NOT NULL,
    title VARCHAR(128) NOT NULL,
    content VARCHAR(1000) NOT NULL,
    link VARCHAR(255),
    type VARCHAR(32) NOT NULL,
    is_read BOOLEAN NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

INSERT INTO db_notification (id, account_id, title, content, link, type, is_read, created_at) VALUES
    (12, 7, '系统消息', '欢迎加入', NULL, 'system', TRUE, '2026-10-01 10:00:00+00'),
    (13, 7, '发布了新任务', '完成第一章', '/groups/10', 'group_task_published', FALSE, '2026-10-02 10:00:00+00'),
    (14, 8, '新评论', '收到回复', '/discussions/3', 'discussion', FALSE, '2026-10-03 10:00:00+00'),
    (15, 7, '通知', '开课提醒', NULL, 'system', FALSE, '2026-09-30 10:00:00+00');
