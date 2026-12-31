SET MODE MySQL;
CREATE TABLE db_discussion_post (
    id INT AUTO_INCREMENT PRIMARY KEY, account_id INT NOT NULL, title VARCHAR(150) NOT NULL,
    content VARCHAR(4000) NOT NULL, comment_count INT NOT NULL DEFAULT 0, created_at TIMESTAMP NOT NULL
);
CREATE TABLE db_discussion_comment (
    id INT AUTO_INCREMENT PRIMARY KEY, post_id INT NOT NULL, account_id INT NOT NULL,
    content VARCHAR(1000) NOT NULL, created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_discussion_comment_post FOREIGN KEY (post_id) REFERENCES db_discussion_post(id) ON DELETE CASCADE
);
INSERT INTO db_discussion_post (id, account_id, title, content, comment_count, created_at) VALUES
    (1, 7, '如何学习 Java', '第一行
第二行', 1, '2026-10-01 10:00:00'),
    (2, 8, '资源推荐', '欢迎分享', 0, '2026-10-02 10:00:00');
INSERT INTO db_discussion_comment (id, post_id, account_id, content, created_at) VALUES
    (1, 1, 8, '建议先看官方教程', '2026-10-03 10:00:00');
ALTER TABLE db_discussion_post ALTER COLUMN id RESTART WITH 100;
ALTER TABLE db_discussion_comment ALTER COLUMN id RESTART WITH 100;
