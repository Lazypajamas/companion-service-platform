CREATE TABLE IF NOT EXISTS app_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(50) NOT NULL,
    role VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS child_profile (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    parent_id BIGINT NOT NULL,
    name VARCHAR(50) NOT NULL,
    grade_band VARCHAR(20) NOT NULL,
    notes VARCHAR(1000),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_child_parent FOREIGN KEY (parent_id) REFERENCES app_user(id)
);

CREATE TABLE IF NOT EXISTS tutor_profile (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL UNIQUE,
    education VARCHAR(200) NOT NULL,
    bio VARCHAR(1500) NOT NULL,
    avatar_url VARCHAR(500),
    approval_status VARCHAR(20) NOT NULL,
    review_note VARCHAR(500),
    submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at DATETIME,
    CONSTRAINT fk_tutor_user FOREIGN KEY (user_id) REFERENCES app_user(id)
);

CREATE TABLE IF NOT EXISTS tutor_capability (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tutor_id BIGINT NOT NULL,
    service_type VARCHAR(20) NOT NULL,
    subject VARCHAR(50),
    grade_band VARCHAR(20) NOT NULL,
    lesson_mode VARCHAR(20) NOT NULL,
    CONSTRAINT fk_cap_tutor FOREIGN KEY (tutor_id) REFERENCES tutor_profile(id)
);

CREATE TABLE IF NOT EXISTS companion_order (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    parent_id BIGINT NOT NULL,
    child_id BIGINT NOT NULL,
    tutor_id BIGINT,
    service_type VARCHAR(20) NOT NULL,
    subject VARCHAR(50),
    grade_band VARCHAR(20) NOT NULL,
    lesson_mode VARCHAR(20) NOT NULL,
    goal VARCHAR(1500) NOT NULL,
    current_situation VARCHAR(1500),
    schedule_text VARCHAR(500) NOT NULL,
    address VARCHAR(500),
    status VARCHAR(30) NOT NULL,
    total_sessions INT NOT NULL,
    completed_sessions INT NOT NULL DEFAULT 0,
    review_note VARCHAR(500),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at DATETIME,
    selected_at DATETIME,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_order_parent FOREIGN KEY (parent_id) REFERENCES app_user(id),
    CONSTRAINT fk_order_child FOREIGN KEY (child_id) REFERENCES child_profile(id),
    CONSTRAINT fk_order_tutor FOREIGN KEY (tutor_id) REFERENCES tutor_profile(id),
    KEY idx_order_parent_status (parent_id, status),
    KEY idx_order_tutor_status (tutor_id, status)
);

CREATE TABLE IF NOT EXISTS service_application (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    tutor_id BIGINT NOT NULL,
    message VARCHAR(1000) NOT NULL,
    status VARCHAR(30) NOT NULL,
    applied_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_application_order FOREIGN KEY (order_id) REFERENCES companion_order(id),
    CONSTRAINT fk_application_tutor FOREIGN KEY (tutor_id) REFERENCES tutor_profile(id),
    UNIQUE KEY uk_application_order_tutor (order_id, tutor_id),
    KEY idx_application_order_status (order_id, status)
);

CREATE TABLE IF NOT EXISTS lesson_appointment (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    tutor_id BIGINT NOT NULL,
    start_at DATETIME NOT NULL,
    end_at DATETIME NOT NULL,
    status VARCHAR(30) NOT NULL,
    check_in_at DATETIME,
    check_out_at DATETIME,
    parent_feedback VARCHAR(1500),
    cancellation_reason VARCHAR(500),
    admin_resolution VARCHAR(500),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_lesson_order FOREIGN KEY (order_id) REFERENCES companion_order(id),
    CONSTRAINT fk_lesson_tutor FOREIGN KEY (tutor_id) REFERENCES tutor_profile(id),
    UNIQUE KEY uk_lesson_order_time (order_id, start_at, end_at),
    KEY idx_lesson_order_time (order_id, start_at)
);

CREATE TABLE IF NOT EXISTS growth_plan (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id BIGINT NOT NULL UNIQUE,
    tutor_id BIGINT NOT NULL,
    overall_goal VARCHAR(1200) NOT NULL,
    phase_plan VARCHAR(3000) NOT NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_plan_order FOREIGN KEY (order_id) REFERENCES companion_order(id),
    CONSTRAINT fk_plan_tutor FOREIGN KEY (tutor_id) REFERENCES tutor_profile(id)
);

CREATE TABLE IF NOT EXISTS growth_report (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    appointment_id BIGINT NOT NULL UNIQUE,
    study_completion VARCHAR(1500) NOT NULL,
    homework_completion VARCHAR(1500),
    focus_habit VARCHAR(1500),
    emotion_state VARCHAR(1500),
    highlights VARCHAR(1500),
    problems VARCHAR(1500),
    next_plan VARCHAR(1500),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_report_lesson FOREIGN KEY (appointment_id) REFERENCES lesson_appointment(id)
);

CREATE TABLE IF NOT EXISTS order_event (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    actor_id BIGINT,
    action VARCHAR(50) NOT NULL,
    note VARCHAR(1000),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_event_order FOREIGN KEY (order_id) REFERENCES companion_order(id),
    KEY idx_event_order (order_id, created_at)
);

CREATE TABLE IF NOT EXISTS notification (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    title VARCHAR(100) NOT NULL,
    content VARCHAR(1000) NOT NULL,
    ref_type VARCHAR(30),
    ref_id BIGINT,
    read_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    KEY idx_notification_user_read (user_id, read_at, created_at)
);

