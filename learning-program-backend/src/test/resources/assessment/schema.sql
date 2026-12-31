SET MODE MySQL;
CREATE TABLE db_dictionary (
    id INT AUTO_INCREMENT PRIMARY KEY, word VARCHAR(255) NOT NULL, translation VARCHAR(2000)
);
CREATE TABLE db_cet4 (
    id INT AUTO_INCREMENT PRIMARY KEY, word VARCHAR(255) NOT NULL, translation VARCHAR(512)
);
CREATE TABLE db_cet6 (
    id INT AUTO_INCREMENT PRIMARY KEY, word VARCHAR(255) NOT NULL, translation VARCHAR(512)
);
CREATE TABLE db_test_type (
    id INT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(50) NOT NULL UNIQUE, name VARCHAR(100) NOT NULL,
    description VARCHAR(255), created_at TIMESTAMP NOT NULL
);
CREATE TABLE db_test_question (
    id INT AUTO_INCREMENT PRIMARY KEY, type_id INT NOT NULL, kind VARCHAR(20) NOT NULL,
    content VARCHAR(4000) NOT NULL, created_at TIMESTAMP NOT NULL
);
CREATE TABLE db_test_record (
    id INT AUTO_INCREMENT PRIMARY KEY, account_id INT NOT NULL, category VARCHAR(20) NOT NULL,
    source VARCHAR(10), type_id INT, set_id INT, type_name VARCHAR(100),
    total_count INT NOT NULL, correct_count INT NOT NULL, wrong_count INT NOT NULL,
    score INT NOT NULL, duration_seconds INT NOT NULL DEFAULT 0, detail VARCHAR(4000),
    created_at TIMESTAMP NOT NULL
);
CREATE TABLE db_question_set (
    id INT AUTO_INCREMENT PRIMARY KEY, title VARCHAR(100) NOT NULL, description VARCHAR(255),
    created_at TIMESTAMP NOT NULL
);
CREATE TABLE db_question_set_item (
    id INT AUTO_INCREMENT PRIMARY KEY, set_id INT NOT NULL, question_id INT NOT NULL,
    UNIQUE (set_id, question_id)
);

INSERT INTO db_dictionary (id, word, translation) VALUES (1, 'apple', 'n. 苹果');
INSERT INTO db_cet4 (id, word, translation) VALUES (1, 'apple', 'n. 苹果'), (2, 'book', 'n. 书');
INSERT INTO db_cet6 (id, word, translation) VALUES (1, 'abstract', 'adj. 抽象的');
INSERT INTO db_test_type (id, code, name, description, created_at) VALUES
    (1, 'java', 'Java 基础', 'Java 入门', '2026-10-01 10:00:00');
INSERT INTO db_question_set (id, title, description, created_at) VALUES
    (1, '第一章练习', 'Java 入门题', '2026-10-01 10:00:00'),
    (2, '空题集', NULL, '2026-10-02 10:00:00');
INSERT INTO db_test_question (id, type_id, kind, content, created_at) VALUES
    (1, 1, 'single', '{"stem":"Java 入口方法？","options":[{"key":"A","text":"main"},{"key":"B","text":"run"}],"answer":["A"],"analysis":"main 是入口"}', '2026-10-01 10:00:00'),
    (2, 1, 'blank', '{"stem":"Java 中 ____ 是继承关键字","options":[],"answer":["extends"],"analysis":null}', '2026-10-01 10:05:00'),
    (3, 1, 'single', '{"stem":"未加入题集的题目","options":[{"key":"A","text":"x"},{"key":"B","text":"y"}],"answer":["B"],"analysis":null}', '2026-10-01 10:10:00');
-- 先关联题目 2 再关联题目 1，用于核对题集详情按关联顺序返回
INSERT INTO db_question_set_item (id, set_id, question_id) VALUES (10, 1, 2), (11, 1, 1);
ALTER TABLE db_test_question ALTER COLUMN id RESTART WITH 100;
ALTER TABLE db_test_record ALTER COLUMN id RESTART WITH 100;
