CREATE TABLE topics (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(80) NOT NULL,
    description VARCHAR(255) NOT NULL,
    CONSTRAINT uk_topics_code UNIQUE (code)
);

CREATE TABLE problems (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    slug VARCHAR(100) NOT NULL,
    title VARCHAR(140) NOT NULL,
    difficulty VARCHAR(20) NOT NULL,
    difficulty_rating INT NOT NULL,
    description_md TEXT NOT NULL,
    constraints_json TEXT NOT NULL,
    starter_code TEXT NOT NULL,
    time_limit_ms INT NOT NULL DEFAULT 2000,
    memory_limit_kb INT NOT NULL DEFAULT 262144,
    comparison_policy VARCHAR(30) NOT NULL DEFAULT 'TRIMMED_LINES',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_problems_slug UNIQUE (slug),
    CONSTRAINT fk_problems_creator FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_problems_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    CONSTRAINT chk_problems_policy CHECK (comparison_policy IN ('EXACT', 'TRIMMED_LINES', 'FLOAT_TOLERANCE')),
    CONSTRAINT chk_problems_rating CHECK (difficulty_rating BETWEEN 400 AND 3500)
);

CREATE INDEX idx_problems_active_difficulty ON problems (active, difficulty);

CREATE TABLE problem_topics (
    problem_id BIGINT NOT NULL,
    topic_id BIGINT NOT NULL,
    PRIMARY KEY (problem_id, topic_id),
    CONSTRAINT fk_problem_topics_problem FOREIGN KEY (problem_id) REFERENCES problems (id) ON DELETE CASCADE,
    CONSTRAINT fk_problem_topics_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE RESTRICT
);

CREATE INDEX idx_problem_topics_topic ON problem_topics (topic_id);

CREATE TABLE test_cases (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    problem_id BIGINT NOT NULL,
    visibility VARCHAR(20) NOT NULL,
    input_data MEDIUMTEXT NOT NULL,
    expected_output MEDIUMTEXT NOT NULL,
    sort_order INT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_test_cases_problem_order UNIQUE (problem_id, sort_order),
    CONSTRAINT fk_test_cases_problem FOREIGN KEY (problem_id) REFERENCES problems (id) ON DELETE CASCADE,
    CONSTRAINT chk_test_cases_visibility CHECK (visibility IN ('SAMPLE', 'PUBLIC', 'HIDDEN', 'EDGE'))
);

CREATE INDEX idx_test_cases_problem_vis ON test_cases (problem_id, visibility);

CREATE TABLE problem_hints (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    problem_id BIGINT NOT NULL,
    hint_level TINYINT NOT NULL,
    content_md TEXT NOT NULL,
    CONSTRAINT uk_problem_hints_level UNIQUE (problem_id, hint_level),
    CONSTRAINT fk_problem_hints_problem FOREIGN KEY (problem_id) REFERENCES problems (id) ON DELETE CASCADE,
    CONSTRAINT chk_problem_hints_level CHECK (hint_level BETWEEN 1 AND 4)
);
