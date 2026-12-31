SET MODE MySQL;
CREATE TABLE db_learning_resource (
    id INT AUTO_INCREMENT PRIMARY KEY, title VARCHAR(100) NOT NULL, description VARCHAR(255),
    file_name VARCHAR(255) NOT NULL, stored_name VARCHAR(100) NOT NULL,
    storage VARCHAR(16) NOT NULL DEFAULT 'local', content_type VARCHAR(100),
    file_size BIGINT NOT NULL DEFAULT 0, visible BOOLEAN NOT NULL DEFAULT TRUE,
    account_id INT, created_at TIMESTAMP NOT NULL
);
CREATE TABLE db_resource_access_log (
    id INT AUTO_INCREMENT PRIMARY KEY, account_id INT NOT NULL, resource_id INT NOT NULL,
    accessed_at TIMESTAMP NOT NULL, UNIQUE (account_id, resource_id)
);
INSERT INTO db_learning_resource (id, title, description, file_name, stored_name, storage, content_type, file_size, visible, account_id, created_at) VALUES
    (1, 'Java 讲义', '入门讲义', 'java.pdf', 'missing-java.pdf', 'local', 'application/pdf', 1024, TRUE, 9, '2026-10-01 09:00:00'),
    (2, '隐藏资料', NULL, 'secret.pdf', 'missing-secret.pdf', 'local', 'application/pdf', 2048, FALSE, 9, '2026-10-02 09:00:00');
ALTER TABLE db_learning_resource ALTER COLUMN id RESTART WITH 100;
