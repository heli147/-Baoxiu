-- ============================================================
-- 宿舍报修系统数据库初始化脚本（幂等）
-- Spring 启动时（spring.sql.init.mode=always）自动执行：
--   * CREATE TABLE IF NOT EXISTS 保证新库一次建好；
--   * 通过 information_schema + 动态 SQL 给旧库补列、补索引、重建约束；
--   * 可重复执行，不会因对象已存在而报错。
-- ============================================================
-- 工单主表：category 报修类别，status 状态，worker_id 为空表示未指派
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
    CONSTRAINT ck_order_status CHECK (status IN ('OPEN','ASSIGNED','IN_PROGRESS','DONE','CANCELLED')),
    CONSTRAINT ck_order_worker CHECK (
        (status IN ('OPEN','CANCELLED') AND worker_id IS NULL)
        OR (status NOT IN ('OPEN','CANCELLED') AND worker_id IS NOT NULL)
    )
) ENGINE=InnoDB;
-- 工单流转事件表：记录每次状态变更的操作人、动作与时间线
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

-- 工单评价表：一张工单最多一条评价（uk_review_order），评分 1~5 星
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

-- 用户表：role 区分 STUDENT / WORKER / ADMIN；password_hash 为 BCrypt 摘要
CREATE TABLE IF NOT EXISTS app_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(50) NOT NULL,
    password_hash CHAR(64) NOT NULL,
    role VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    display_name VARCHAR(50) NOT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    skill_note VARCHAR(100),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    CONSTRAINT ck_user_role CHECK (role IN ('STUDENT','WORKER','ADMIN'))
) ENGINE=InnoDB;

-- 登录会话表：token 即登录令牌，created_at 用于过期清理
CREATE TABLE IF NOT EXISTS user_session (
    token CHAR(36) NOT NULL,
    user_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (token),
    KEY idx_session_user (user_id),
    KEY idx_session_created (created_at),
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES app_user(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS repair_skill (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(30) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS repair_skill_term (
    term VARCHAR(100) COLLATE utf8mb4_bin PRIMARY KEY,
    label VARCHAR(30) NOT NULL,
    skill_id BIGINT NOT NULL,
    canonical BOOLEAN NOT NULL,
    FOREIGN KEY (skill_id) REFERENCES repair_skill(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS worker_repair_skill (
    user_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, skill_id),
    FOREIGN KEY (user_id) REFERENCES app_user(id),
    FOREIGN KEY (skill_id) REFERENCES repair_skill(id)
) ENGINE=InnoDB;

SET @sql = IF(EXISTS(SELECT 1 FROM information_schema.columns
    WHERE table_schema=DATABASE() AND table_name='work_order' AND column_name='skill_id'),
    'SELECT 1', 'ALTER TABLE work_order ADD COLUMN skill_id BIGINT NULL, ADD FOREIGN KEY (skill_id) REFERENCES repair_skill(id)');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = IF(EXISTS(SELECT 1 FROM information_schema.columns
    WHERE table_schema=DATABASE() AND table_name='work_order' AND column_name='skill_request'),
    'SELECT 1', 'ALTER TABLE work_order ADD COLUMN skill_request VARCHAR(30) NULL');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 旧库补齐 app_user.skill_note（幂等：列不存在时才新增）。
SET @col_missing = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'app_user' AND COLUMN_NAME = 'skill_note');
SET @ddl = IF(@col_missing = 0,
    'ALTER TABLE app_user ADD COLUMN skill_note VARCHAR(100) AFTER enabled',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 管理员账号由系统预置：admin / admin123（密码以 BCrypt 加盐哈希保存）
INSERT IGNORE INTO app_user (username, password_hash, role, display_name)
VALUES ('admin', '$2a$10$gyh/aFTyXKWvc.CIgGNzt.PpaE1vJ5U9z9vj7Iire5bCZt.DaEOdG', 'ADMIN', '管理员');

-- 旧版本用未加盐 SHA-256 保存的管理员密码，启动时自动升级为 BCrypt。
UPDATE app_user
SET password_hash = '$2a$10$gyh/aFTyXKWvc.CIgGNzt.PpaE1vJ5U9z9vj7Iire5bCZt.DaEOdG'
WHERE username = 'admin'
  AND password_hash = 'bf6b5bdb74c79ece9fc0ad0ac9fb0359f9555d4f35a83b2e6ec69ae99e09603d';

-- 工单图片表：只保存文件名与元数据，文件本身存放在 app.upload-dir 目录
CREATE TABLE IF NOT EXISTS order_image (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    uploader_id BIGINT NOT NULL,
    file_name VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    content_type VARCHAR(50) NOT NULL,
    size_bytes INT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_image_order (order_id, id),
    CONSTRAINT fk_image_order FOREIGN KEY (order_id) REFERENCES work_order(id)
) ENGINE=InnoDB;

-- 站内通知表：read_flag=1 表示已读，order_id 关联相关工单
CREATE TABLE IF NOT EXISTS notification (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    type VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    order_id BIGINT,
    content VARCHAR(200) NOT NULL,
    read_flag TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_notify_user (user_id, read_flag, id),
    CONSTRAINT fk_notify_user FOREIGN KEY (user_id) REFERENCES app_user(id)
) ENGINE=InnoDB;

-- 约束幂等重建：每次启动先删后加，使旧库与新库收敛到含 CANCELLED 的新定义。
ALTER TABLE work_order DROP CHECK ck_order_status;
ALTER TABLE work_order ADD CONSTRAINT ck_order_status
    CHECK (status IN ('OPEN','ASSIGNED','IN_PROGRESS','DONE','CANCELLED'));
ALTER TABLE work_order DROP CHECK ck_order_worker;
ALTER TABLE work_order ADD CONSTRAINT ck_order_worker CHECK (
    (status IN ('OPEN','CANCELLED') AND worker_id IS NULL)
    OR (status NOT IN ('OPEN','CANCELLED') AND worker_id IS NOT NULL));

-- 维修工技能表：用户与报修类别的多对多关系
CREATE TABLE IF NOT EXISTS worker_skill (
    user_id BIGINT NOT NULL,
    category VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    PRIMARY KEY (user_id, category),
    CONSTRAINT fk_skill_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    CONSTRAINT ck_skill_category CHECK (category IN ('ELECTRICAL','PLUMBING','AC','OTHER'))
) ENGINE=InnoDB;

-- ============ v3 功能扩展：优先级 / 联系电话 / 期望上门时间 / 工单留言 ============
-- 幂等补列：information_schema 判断列是否存在，已存在则执行 DO 0 空操作，旧库启动时自动升级。
SET @col_missing = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'work_order' AND COLUMN_NAME = 'priority');
SET @ddl = IF(@col_missing = 0,
    'ALTER TABLE work_order ADD COLUMN priority VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT ''NORMAL'' AFTER category',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @col_missing = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'work_order' AND COLUMN_NAME = 'contact_phone');
SET @ddl = IF(@col_missing = 0,
    'ALTER TABLE work_order ADD COLUMN contact_phone VARCHAR(30) AFTER room',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @col_missing = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'work_order' AND COLUMN_NAME = 'expect_time');
SET @ddl = IF(@col_missing = 0,
    'ALTER TABLE work_order ADD COLUMN expect_time VARCHAR(40) AFTER contact_phone',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 工单留言表：学生与维修工在工单下的沟通记录（author_role 记录发言角色）
CREATE TABLE IF NOT EXISTS order_comment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    author_role VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    content VARCHAR(500) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_comment_order (order_id, id),
    CONSTRAINT fk_comment_order FOREIGN KEY (order_id) REFERENCES work_order(id)
) ENGINE=InnoDB;

-- 已存在的旧库补齐性能索引（幂等：索引不存在时才创建）。新库在上面建表时已包含。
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
-- 兼容已有数据库
SET @ddl_dispatch := IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='app_user' AND COLUMN_NAME='on_duty'),
    'SELECT 1', 'ALTER TABLE app_user ADD COLUMN on_duty TINYINT(1) NOT NULL DEFAULT 0');
PREPARE stmt_dispatch FROM @ddl_dispatch;
EXECUTE stmt_dispatch;
DEALLOCATE PREPARE stmt_dispatch;

-- 兼容已有数据库
SET @ddl_dispatch := IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_order' AND COLUMN_NAME='dispatch_state'),
    'SELECT 1', 'ALTER TABLE work_order ADD COLUMN dispatch_state VARCHAR(16) NULL');
PREPARE stmt_dispatch FROM @ddl_dispatch;
EXECUTE stmt_dispatch;
DEALLOCATE PREPARE stmt_dispatch;

-- 兼容已有数据库
SET @ddl_dispatch := IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_order' AND COLUMN_NAME='response_due_at'),
    'SELECT 1', 'ALTER TABLE work_order ADD COLUMN response_due_at DATETIME(6) NULL');
PREPARE stmt_dispatch FROM @ddl_dispatch;
EXECUTE stmt_dispatch;
DEALLOCATE PREPARE stmt_dispatch;

-- 兼容已有数据库
SET @ddl_dispatch := IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_order' AND COLUMN_NAME='offer_due_at'),
    'SELECT 1', 'ALTER TABLE work_order ADD COLUMN offer_due_at DATETIME(6) NULL');
PREPARE stmt_dispatch FROM @ddl_dispatch;
EXECUTE stmt_dispatch;
DEALLOCATE PREPARE stmt_dispatch;

-- 兼容已有数据库
SET @ddl_dispatch := IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_order' AND COLUMN_NAME='responded_at'),
    'SELECT 1', 'ALTER TABLE work_order ADD COLUMN responded_at DATETIME(6) NULL');
PREPARE stmt_dispatch FROM @ddl_dispatch;
EXECUTE stmt_dispatch;
DEALLOCATE PREPARE stmt_dispatch;

-- 旧版未接单的其他工单没有具体技能，等待管理员补录。
UPDATE work_order SET dispatch_state='MANUAL'
WHERE category='OTHER' AND skill_id IS NULL AND status='OPEN' AND dispatch_state IS NULL;
SET @ddl_dispatch := IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_order' AND COLUMN_NAME='next_dispatch_at'),
    'SELECT 1', 'ALTER TABLE work_order ADD COLUMN next_dispatch_at DATETIME(6) NULL');
PREPARE stmt_dispatch FROM @ddl_dispatch;
EXECUTE stmt_dispatch;
DEALLOCATE PREPARE stmt_dispatch;

SET @ddl_dispatch := IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_order' AND COLUMN_NAME='dispatch_started_at'),
    'SELECT 1', 'ALTER TABLE work_order ADD COLUMN dispatch_started_at DATETIME(6) NULL');
PREPARE stmt_dispatch FROM @ddl_dispatch;
EXECUTE stmt_dispatch;
DEALLOCATE PREPARE stmt_dispatch;

SET @ddl_dispatch := IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='work_order' AND COLUMN_NAME='dispatch_paused'),
    'SELECT 1', 'ALTER TABLE work_order ADD COLUMN dispatch_paused TINYINT(1) NOT NULL DEFAULT 0');
PREPARE stmt_dispatch FROM @ddl_dispatch;
EXECUTE stmt_dispatch;
DEALLOCATE PREPARE stmt_dispatch;

CREATE TABLE IF NOT EXISTS dispatch_policy (
    id INT NOT NULL PRIMARY KEY,
    normal_pool INT NOT NULL,
    urgent_pool INT NOT NULL,
    normal_confirm INT NOT NULL,
    urgent_confirm INT NOT NULL,
    critical_confirm INT NOT NULL,
    normal_retry INT NOT NULL,
    urgent_retry INT NOT NULL,
    critical_retry INT NOT NULL
) ENGINE=InnoDB;
