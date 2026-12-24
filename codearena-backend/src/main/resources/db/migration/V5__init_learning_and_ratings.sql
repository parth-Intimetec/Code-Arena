CREATE TABLE user_problem_progress (
    user_id BIGINT NOT NULL,
    problem_id BIGINT NOT NULL,
    attempts_count INT NOT NULL DEFAULT 0,
    first_accepted_at TIMESTAMP(3) NULL,
    best_time_ms INT NULL,
    best_quality_score INT NULL,
    highest_hint_level_used TINYINT NOT NULL DEFAULT 0,
    last_attempted_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (user_id, problem_id),
    CONSTRAINT fk_progress_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_progress_problem FOREIGN KEY (problem_id) REFERENCES problems (id) ON DELETE CASCADE,
    CONSTRAINT chk_progress_hint_level CHECK (highest_hint_level_used BETWEEN 0 AND 4)
);

CREATE TABLE user_topic_stats (
    user_id BIGINT NOT NULL,
    topic_id BIGINT NOT NULL,
    attempted_problems INT NOT NULL DEFAULT 0,
    solved_problems INT NOT NULL DEFAULT 0,
    recent_failure_streak INT NOT NULL DEFAULT 0,
    last_attempted_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (user_id, topic_id),
    CONSTRAINT fk_topic_stats_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_topic_stats_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE CASCADE
);

CREATE INDEX idx_user_topic_stats_streak ON user_topic_stats (user_id, recent_failure_streak DESC);

CREATE TABLE rating_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    submission_id BIGINT NOT NULL,
    old_rating INT NOT NULL,
    new_rating INT NOT NULL,
    delta INT NOT NULL,
    formula_version VARCHAR(32) NOT NULL,
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT uk_rating_history_submission UNIQUE (submission_id),
    CONSTRAINT fk_rating_history_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_rating_history_submission FOREIGN KEY (submission_id) REFERENCES submissions (id) ON DELETE CASCADE
);

CREATE INDEX idx_rating_history_user_created ON rating_history (user_id, created_at DESC);
