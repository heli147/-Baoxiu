-- ============================================================
-- 实验二《抢单与进度跟踪》数据库初始化脚本
-- 数据库：dorm_repair_day02（与实验一 dorm_repair_day01 相互独立）
-- 使用方式（需要 MySQL 管理员账号，例如 root）：
--   mysql -uroot -p --default-character-set=utf8mb4 < sql/day02-init.sql
-- 注意：表结构同时写在 src/main/resources/db/schema.sql 中，
--       应用启动时（spring.sql.init.mode=always）会自动执行；本文件用于提交与手工初始化。
-- ============================================================

CREATE DATABASE IF NOT EXISTS dorm_repair_day02
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- 本机应用连接使用 dorm_repair 账号；换电脑首次初始化时可按需创建账号并授权。
-- 若账号已存在可忽略 CREATE USER 的报错。
CREATE USER IF NOT EXISTS 'dorm_repair'@'%' IDENTIFIED BY 'DormRepair@2026';
GRANT ALL PRIVILEGES ON `dorm_repair_day02`.* TO 'dorm_repair'@'%';
FLUSH PRIVILEGES;

USE dorm_repair_day02;

-- 实验一：工单主表（当前状态与负责人）
CREATE TABLE IF NOT EXISTS work_order (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    category VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    room VARCHAR(80) NOT NULL,
    description VARCHAR(500) NOT NULL,
    status VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'OPEN',
    worker_id BIGINT,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_order_student (student_id),
    KEY idx_order_worker (worker_id),
    KEY idx_order_status (status),
    CONSTRAINT ck_order_category CHECK (category IN ('ELECTRICAL','PLUMBING','AC','OTHER')),
    CONSTRAINT ck_order_status CHECK (status IN ('OPEN','ASSIGNED','IN_PROGRESS','DONE')),
    CONSTRAINT ck_order_worker CHECK (
        (status = 'OPEN' AND worker_id IS NULL) OR (status <> 'OPEN' AND worker_id IS NOT NULL)
    )
) ENGINE=InnoDB;

-- 实验二新增：工单历史事件表（一条工单对应多条事件，order_id 外键关联 work_order.id）
CREATE TABLE IF NOT EXISTS order_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    action VARCHAR(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    status VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    note VARCHAR(200),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_event_order (order_id, id),
    CONSTRAINT fk_event_order FOREIGN KEY (order_id) REFERENCES work_order(id)
) ENGINE=InnoDB;

-- ============================================================
-- 以下为合并队友仓库（heli147/-Baoxiu）后新增的表：评价 / 账号 / 登录会话
-- ============================================================

CREATE TABLE IF NOT EXISTS order_review (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    rating TINYINT NOT NULL,
    comment VARCHAR(500),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_review_order (order_id),
    KEY idx_review_student (student_id),
    CONSTRAINT fk_review_order FOREIGN KEY (order_id) REFERENCES work_order(id),
    CONSTRAINT ck_review_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS app_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(50) NOT NULL,
    password_hash CHAR(64) NOT NULL,
    role VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    display_name VARCHAR(50) NOT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    CONSTRAINT ck_user_role CHECK (role IN ('STUDENT','WORKER','ADMIN'))
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS user_session (
    token CHAR(36) NOT NULL,
    user_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (token),
    KEY idx_session_user (user_id),
    KEY idx_session_created (created_at),
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES app_user(id)
) ENGINE=InnoDB;

-- 管理员账号由系统预置：admin / admin123（密码以 BCrypt 加盐哈希保存）
INSERT IGNORE INTO app_user (username, password_hash, role, display_name)
VALUES ('admin', '$2a$10$gyh/aFTyXKWvc.CIgGNzt.PpaE1vJ5U9z9vj7Iire5bCZt.DaEOdG', 'ADMIN', '管理员');

-- 旧版本 SHA-256 管理员密码升级为 BCrypt
UPDATE app_user
SET password_hash = '$2a$10$gyh/aFTyXKWvc.CIgGNzt.PpaE1vJ5U9z9vj7Iire5bCZt.DaEOdG'
WHERE username = 'admin'
  AND password_hash = 'bf6b5bdb74c79ece9fc0ad0ac9fb0359f9555d4f35a83b2e6ec69ae99e09603d';

-- 已存在的旧库补齐索引（幂等）
SET @idx_order_status := (SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'work_order' AND INDEX_NAME = 'idx_order_status');
SET @ddl_order_status := IF(@idx_order_status = 0,
    'ALTER TABLE work_order ADD INDEX idx_order_status (status)', 'SELECT 1');
PREPARE stmt_order_status FROM @ddl_order_status;
EXECUTE stmt_order_status;
DEALLOCATE PREPARE stmt_order_status;

SET @idx_session_created := (SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_session' AND INDEX_NAME = 'idx_session_created');
SET @ddl_session_created := IF(@idx_session_created = 0,
    'ALTER TABLE user_session ADD INDEX idx_session_created (created_at)', 'SELECT 1');
PREPARE stmt_session_created FROM @ddl_session_created;
EXECUTE stmt_session_created;
DEALLOCATE PREPARE stmt_session_created;