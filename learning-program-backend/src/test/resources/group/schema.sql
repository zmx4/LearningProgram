CREATE TABLE db_study_group_member (
    id INT PRIMARY KEY, group_id INT, account_id INT, role VARCHAR(16), joined_at TIMESTAMP,
    UNIQUE (group_id, account_id)
);
CREATE TABLE db_group_task_finish (
    id INT AUTO_INCREMENT PRIMARY KEY, group_id INT, task_id INT, account_id INT,
    completed_at TIMESTAMP, points_awarded INT, UNIQUE (task_id, account_id)
);
