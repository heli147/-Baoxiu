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