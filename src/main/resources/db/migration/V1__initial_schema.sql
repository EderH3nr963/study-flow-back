CREATE TABLE users (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    two_factor_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE,
    version INT NOT NULL DEFAULT 1
);

CREATE TABLE subjects (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    description TEXT,
    priority INT NOT NULL DEFAULT 3,
    color VARCHAR(7) NOT NULL DEFAULT '#000000',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    estimated_duration INT,
    sort_order INT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX idx_subjects_user ON subjects(user_id);

CREATE TABLE topics (
    id UUID PRIMARY KEY,
    subject_id UUID NOT NULL REFERENCES subjects(id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    sort_order INT,
    priority INT,
    studied BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX idx_topics_subject ON topics(subject_id);

CREATE TABLE study_configs (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE UNIQUE,
    subjects_per_day INT NOT NULL DEFAULT 3,
    reviews_per_day INT NOT NULL DEFAULT 3,
    weekly_mock_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    weekly_simulation_day VARCHAR(20),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE TABLE study_config_weekdays (
    study_config_id UUID NOT NULL REFERENCES study_configs(id) ON DELETE CASCADE,
    day_of_week VARCHAR(20) NOT NULL
);

CREATE INDEX idx_study_configs_user ON study_configs(user_id);
CREATE INDEX idx_study_config_weekdays_config ON study_config_weekdays(study_config_id);

CREATE TABLE auth_sessions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    refresh_token_hash VARCHAR(255) NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    user_agent VARCHAR(255),
    location VARCHAR(255),
    login_at TIMESTAMP WITHOUT TIME ZONE,
    device_type VARCHAR(100)
);

CREATE INDEX idx_auth_sessions_user ON auth_sessions(user_id);

CREATE TABLE study_sessions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    subject_id UUID REFERENCES subjects(id) ON DELETE CASCADE,
    topic_id UUID REFERENCES topics(id) ON DELETE SET NULL,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    finished_at TIMESTAMP WITHOUT TIME ZONE,
    actual_duration INT,
    planned_duration INT,
    session_type VARCHAR(20) NOT NULL DEFAULT 'STUDY',
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    total_questions INTEGER,
    correct_questions INTEGER,
    incorrect_questions INTEGER
);

CREATE INDEX idx_sessions_user ON study_sessions(user_id);
CREATE INDEX idx_sessions_subject ON study_sessions(subject_id);
CREATE INDEX idx_study_sessions_user_type ON study_sessions(user_id, session_type);

CREATE TABLE reviews (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    topic_id UUID NOT NULL REFERENCES topics(id) ON DELETE CASCADE,
    original_study_session_id UUID REFERENCES study_sessions(id) ON DELETE SET NULL,
    study_session_id UUID,
    scheduled_date DATE NOT NULL,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    review_level INT NOT NULL DEFAULT 1,
    performance VARCHAR(30),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL
);

CREATE INDEX idx_reviews_user ON reviews(user_id);
CREATE INDEX idx_reviews_topic ON reviews(topic_id);

CREATE TABLE mock_exams (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(200),
    description TEXT,
    exam_date DATE NOT NULL,
    start_time TIME,
    end_time TIME,
    board VARCHAR(200),
    notice VARCHAR(500),
    blank_answers INTEGER,
    score DOUBLE PRECISION,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    study_session_id UUID REFERENCES study_sessions(id) ON DELETE SET NULL,
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX idx_mock_exams_user ON mock_exams(user_id);
CREATE INDEX idx_mock_exams_study_session ON mock_exams(study_session_id);
CREATE INDEX idx_mock_exams_user_date ON mock_exams(user_id, exam_date);
