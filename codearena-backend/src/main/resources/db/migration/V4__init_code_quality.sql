CREATE TABLE quality_rules (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    rule_code VARCHAR(64) NOT NULL,
    category VARCHAR(64) NOT NULL,
    description VARCHAR(500) NOT NULL,
    default_severity VARCHAR(16) NOT NULL,
    penalty_points INT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    config_json TEXT NOT NULL,
    updated_by BIGINT NULL,
    updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT uk_quality_rules_code UNIQUE (rule_code),
    CONSTRAINT fk_quality_rules_updater FOREIGN KEY (updated_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_quality_rules_category CHECK (category IN (
        'STYLE_VIOLATION', 'NAMING_CONVENTION', 'UNUSED_CODE', 'CODE_DUPLICATION',
        'COMPLEXITY_WARNING', 'PERFORMANCE_WARNING', 'MAINTAINABILITY_WARNING'
    )),
    CONSTRAINT chk_quality_rules_severity CHECK (default_severity IN ('INFO', 'LOW', 'MEDIUM', 'HIGH')),
    CONSTRAINT chk_quality_rules_penalty CHECK (penalty_points BETWEEN 0 AND 50)
);

CREATE TABLE submission_quality_findings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    submission_id BIGINT NOT NULL,
    rule_code VARCHAR(64) NOT NULL,
    category VARCHAR(64) NOT NULL,
    severity VARCHAR(16) NOT NULL,
    line_number INT NOT NULL,
    message TEXT NOT NULL,
    suggestion TEXT NOT NULL,
    CONSTRAINT fk_quality_findings_submission FOREIGN KEY (submission_id) REFERENCES submissions (id) ON DELETE CASCADE,
    CONSTRAINT chk_quality_findings_category CHECK (category IN (
        'STYLE_VIOLATION', 'NAMING_CONVENTION', 'UNUSED_CODE', 'CODE_DUPLICATION',
        'COMPLEXITY_WARNING', 'PERFORMANCE_WARNING', 'MAINTAINABILITY_WARNING'
    )),
    CONSTRAINT chk_quality_findings_severity CHECK (severity IN ('INFO', 'LOW', 'MEDIUM', 'HIGH'))
);

CREATE INDEX idx_quality_findings_submission ON submission_quality_findings (submission_id);

INSERT INTO quality_rules (rule_code, category, description, default_severity, penalty_points, enabled, config_json) VALUES
('UNUSED_LOCAL_VARIABLE', 'UNUSED_CODE', 'Flags declared local variables that are never read within their enclosing scope.', 'LOW', 5, TRUE, '{}'),
('UNUSED_IMPORT', 'UNUSED_CODE', 'Flags explicit non-wildcard imports that are never referenced in the file.', 'LOW', 5, TRUE, '{}'),
('NAMING_CONVENTION', 'NAMING_CONVENTION', 'Checks PascalCase types, camelCase methods/variables, and UPPER_SNAKE_CASE constants.', 'LOW', 5, TRUE, '{}'),
('EXCESSIVE_METHOD_LENGTH', 'MAINTAINABILITY_WARNING', 'Flags methods whose body line span exceeds the configured threshold.', 'MEDIUM', 10, TRUE, '{"maxLines":25}'),
('HIGH_CYCLOMATIC_COMPLEXITY', 'COMPLEXITY_WARNING', 'Flags methods whose cyclomatic complexity exceeds the configured threshold.', 'MEDIUM', 10, TRUE, '{"maxComplexity":10}'),
('DEEP_NESTED_LOOP', 'PERFORMANCE_WARNING', 'Flags nested loop depth at or above the configured threshold.', 'HIGH', 15, TRUE, '{"warnAtDepth":2}'),
('STRING_CONCAT_IN_LOOP', 'PERFORMANCE_WARNING', 'Flags String concatenation inside loops and recommends StringBuilder.', 'MEDIUM', 10, TRUE, '{}'),
('EMPTY_BLOCK_STYLE', 'STYLE_VIOLATION', 'Flags empty catch, conditional, or loop blocks.', 'LOW', 5, TRUE, '{}'),
('DUPLICATE_CODE_BLOCK', 'CODE_DUPLICATION', 'Detects repeated normalized AST statement sequences across blocks.', 'MEDIUM', 10, TRUE, '{"minStatements":4}');
