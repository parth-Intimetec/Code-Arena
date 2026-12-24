CREATE TABLE submissions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    problem_id BIGINT NOT NULL,
    language VARCHAR(20) NOT NULL DEFAULT 'JAVA',
    file_name VARCHAR(66) NOT NULL,
    source_code MEDIUMTEXT NOT NULL,
    code_sha256 VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL,
    passed_cases INT NOT NULL DEFAULT 0,
    total_cases INT NOT NULL DEFAULT 0,
    execution_time_ms INT NOT NULL DEFAULT 0,
    memory_used_kb INT NOT NULL DEFAULT 0,
    compiler_output TEXT NULL,
    quality_score TINYINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP NULL,
    CONSTRAINT fk_submissions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_submissions_problem FOREIGN KEY (problem_id) REFERENCES problems (id) ON DELETE RESTRICT,
    CONSTRAINT chk_submissions_lang CHECK (language IN ('JAVA')),
    CONSTRAINT chk_submissions_status CHECK (status IN (
        'QUEUED', 'COMPILING', 'RUNNING', 'ACCEPTED', 'WRONG_ANSWER',
        'COMPILATION_ERROR', 'RUNTIME_ERROR', 'TIME_LIMIT_EXCEEDED',
        'MEMORY_LIMIT_EXCEEDED', 'INTERNAL_ERROR'
    ))
);

CREATE INDEX idx_submissions_user_created ON submissions (user_id, created_at);
CREATE INDEX idx_submissions_user_problem_status ON submissions (user_id, problem_id, status);

CREATE TABLE submission_test_results (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    submission_id BIGINT NOT NULL,
    test_case_id BIGINT NOT NULL,
    verdict VARCHAR(30) NOT NULL,
    execution_time_ms INT NOT NULL DEFAULT 0,
    memory_used_kb INT NOT NULL DEFAULT 0,
    actual_output_excerpt TEXT NULL,
    CONSTRAINT fk_sub_results_submission FOREIGN KEY (submission_id) REFERENCES submissions (id) ON DELETE CASCADE,
    CONSTRAINT fk_sub_results_test_case FOREIGN KEY (test_case_id) REFERENCES test_cases (id) ON DELETE RESTRICT,
    CONSTRAINT chk_sub_results_verdict CHECK (verdict IN (
        'PASSED', 'WRONG_ANSWER', 'RUNTIME_ERROR', 'TIME_LIMIT_EXCEEDED', 'MEMORY_LIMIT_EXCEEDED'
    ))
);

CREATE INDEX idx_sub_results_submission ON submission_test_results (submission_id);
