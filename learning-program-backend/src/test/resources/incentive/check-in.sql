SET MODE MySQL;
CREATE TABLE db_account_points (
    id INT AUTO_INCREMENT PRIMARY KEY, account_id INT NOT NULL UNIQUE, total_points INT NOT NULL
);
CREATE TABLE db_check_in (
    id INT AUTO_INCREMENT PRIMARY KEY, account_id INT NOT NULL, checkin_date DATE NOT NULL,
    points INT NOT NULL, streak INT NOT NULL, UNIQUE (account_id, checkin_date)
);
