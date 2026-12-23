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
    CONSTRAINT ck_order_status CHECK (status IN ('OPEN','ASSIGNED','IN_PROGRESS','DONE','CANCELLED')),
    CONSTRAINT ck_order_worker CHECK (
        (status IN ('OPEN','CANCELLED') AND worker_id IS NULL)
        OR (status NOT IN ('OPEN','CANCELLED') AND worker_id IS NOT NULL)
    )
) ENGINE=InnoDB;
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
    skill_note VARCHAR(100),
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
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES app_user(id)
) ENGINE=InnoDB;

-- 管理员账号由系统预置：admin / admin123
INSERT IGNORE INTO app_user (username, password_hash, role, display_name)
VALUES ('admin', 'bf6b5bdb74c79ece9fc0ad0ac9fb0359f9555d4f35a83b2e6ec69ae99e09603d', 'ADMIN', '管理员');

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

CREATE TABLE IF NOT EXISTS worker_skill (
    user_id BIGINT NOT NULL,
    category VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    PRIMARY KEY (user_id, category),
    CONSTRAINT fk_skill_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    CONSTRAINT ck_skill_category CHECK (category IN ('ELECTRICAL','PLUMBING','AC','OTHER'))
) ENGINE=InnoDB;
