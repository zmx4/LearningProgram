SET MODE MySQL;
CREATE TABLE db_course (
    id INT AUTO_INCREMENT PRIMARY KEY, title VARCHAR(100) NOT NULL, description VARCHAR(500),
    icon VARCHAR(16), sort_order INT NOT NULL DEFAULT 0, created_at TIMESTAMP NOT NULL,
    reward_points INT NOT NULL DEFAULT 0
);
CREATE TABLE db_course_chapter (
    id INT AUTO_INCREMENT PRIMARY KEY, course_id INT NOT NULL, title VARCHAR(150) NOT NULL,
    content VARCHAR(4000), sort_order INT NOT NULL DEFAULT 0, created_at TIMESTAMP NOT NULL
);
CREATE TABLE db_course_progress (
    id INT AUTO_INCREMENT PRIMARY KEY, account_id INT NOT NULL, course_id INT NOT NULL,
    chapter_id INT NOT NULL, duration_seconds INT NOT NULL DEFAULT 0,
    studied_count INT NOT NULL DEFAULT 1, created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL,
    UNIQUE (account_id, chapter_id)
);
CREATE TABLE db_course_question_set (
    id INT AUTO_INCREMENT PRIMARY KEY, course_id INT NOT NULL, set_id INT NOT NULL,
    sort_order INT NOT NULL DEFAULT 0, created_at TIMESTAMP NOT NULL, UNIQUE (course_id, set_id)
);
CREATE TABLE db_course_reward (
    id INT AUTO_INCREMENT PRIMARY KEY, account_id INT NOT NULL, course_id INT NOT NULL,
    points INT NOT NULL, created_at TIMESTAMP NOT NULL, UNIQUE (account_id, course_id)
);
CREATE TABLE db_course_study_log (
    id INT AUTO_INCREMENT PRIMARY KEY, account_id INT NOT NULL, course_id INT NOT NULL,
    chapter_id INT NOT NULL, duration_seconds INT NOT NULL, created_at TIMESTAMP NOT NULL
);
INSERT INTO db_course (id, title, description, icon, sort_order, created_at, reward_points) VALUES
    (1, 'Java 入门', '从零开始学 Java', 'book', 1, '2026-10-01 10:00:00', 10),
    (2, '空课程', NULL, NULL, 2, '2026-10-02 10:00:00', 0);
INSERT INTO db_course_chapter (id, course_id, title, content, sort_order, created_at) VALUES
    (11, 1, '第一章 基础', 'Java 基础内容', 0, '2026-10-01 10:00:00'),
    (12, 1, '第二章 进阶', 'Java 进阶内容', 1, '2026-10-01 10:00:00');
-- 绑定顺序故意先关联题集 2 再关联题集 1，用于核对详情按绑定顺序返回及题量
INSERT INTO db_course_question_set (id, course_id, set_id, sort_order, created_at) VALUES
    (21, 1, 2, 0, '2026-10-01 10:00:00'),
    (22, 1, 1, 1, '2026-10-01 10:00:00');
-- 账号 7 已学完第一章，账号 8 没有任何学习记录
INSERT INTO db_course_progress (id, account_id, course_id, chapter_id, duration_seconds, studied_count, created_at, updated_at) VALUES
    (31, 7, 1, 11, 60, 1, '2026-10-03 10:00:00', '2026-10-03 10:00:00');
ALTER TABLE db_course ALTER COLUMN id RESTART WITH 100;
ALTER TABLE db_course_chapter ALTER COLUMN id RESTART WITH 100;
ALTER TABLE db_course_question_set ALTER COLUMN id RESTART WITH 100;
