CREATE TABLE IF NOT EXISTS app_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(50) NOT NULL,
    role VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS child_profile (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    parent_id BIGINT NOT NULL,
    name VARCHAR(50) NOT NULL,
    grade_band VARCHAR(20) NOT NULL,
    notes VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS tutor_profile (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    education VARCHAR(200) NOT NULL,
    bio VARCHAR(1500) NOT NULL,
    avatar_url VARCHAR(500),
    approval_status VARCHAR(20) NOT NULL,
    review_note VARCHAR(500),
    submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS tutor_capability (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tutor_id BIGINT NOT NULL,
    service_type VARCHAR(20) NOT NULL,
    subject VARCHAR(50),
    grade_band VARCHAR(20) NOT NULL,
    lesson_mode VARCHAR(20) NOT NULL
);

CREATE TABLE IF NOT EXISTS companion_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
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
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMP,
    selected_at TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS service_application (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    tutor_id BIGINT NOT NULL,
    message VARCHAR(1000) NOT NULL,
    status VARCHAR(30) NOT NULL,
    applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (order_id, tutor_id)
);

CREATE TABLE IF NOT EXISTS lesson_appointment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    tutor_id BIGINT NOT NULL,
    start_at TIMESTAMP NOT NULL,
    end_at TIMESTAMP NOT NULL,
    status VARCHAR(30) NOT NULL,
    check_in_at TIMESTAMP,
    check_out_at TIMESTAMP,
    parent_feedback VARCHAR(1500),
    cancellation_reason VARCHAR(500),
    admin_resolution VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (order_id, start_at, end_at)
);

CREATE TABLE IF NOT EXISTS growth_plan (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL UNIQUE,
    tutor_id BIGINT NOT NULL,
    overall_goal VARCHAR(1200) NOT NULL,
    phase_plan VARCHAR(3000) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS growth_report (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    appointment_id BIGINT NOT NULL UNIQUE,
    study_completion VARCHAR(1500) NOT NULL,
    homework_completion VARCHAR(1500),
    focus_habit VARCHAR(1500),
    emotion_state VARCHAR(1500),
    highlights VARCHAR(1500),
    problems VARCHAR(1500),
    next_plan VARCHAR(1500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS order_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    actor_id BIGINT,
    action VARCHAR(50) NOT NULL,
    note VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS notification (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(100) NOT NULL,
    content VARCHAR(1000) NOT NULL,
    ref_type VARCHAR(30),
    ref_id BIGINT,
    read_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

