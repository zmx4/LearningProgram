CREATE TABLE db_account (
    id INT PRIMARY KEY, username VARCHAR(32), password VARCHAR(64), email VARCHAR(64),
    phone VARCHAR(32), bio VARCHAR(100), avatar VARCHAR(100), role VARCHAR(16), points INT,
    totp_secret VARCHAR(64), totp_enabled BOOLEAN, register_time TIMESTAMP
);
INSERT INTO db_account (id, username, role) VALUES
    (7, 'student7', 'user'), (8, 'student8', 'user'), (9, 'teacher9', 'admin');
