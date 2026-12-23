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