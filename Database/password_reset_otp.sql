CREATE TABLE IF NOT EXISTS password_reset_links (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    token_hash CHAR(64) NOT NULL,
    expires_at DATETIME NOT NULL,
    used TINYINT(1) NOT NULL DEFAULT 0,
    attempts TINYINT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY idx_password_reset_lookup (email, role, used, expires_at),
    KEY idx_password_reset_rate_limit (email, role, created_at)
);

SET @password_reset_attempts_exists = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'password_reset_links'
      AND column_name = 'attempts'
);

SET @password_reset_attempts_migration = IF(
    @password_reset_attempts_exists = 0,
    'ALTER TABLE password_reset_links ADD COLUMN attempts TINYINT UNSIGNED NOT NULL DEFAULT 0 AFTER used',
    'SELECT 1'
);

PREPARE password_reset_attempts_statement FROM @password_reset_attempts_migration;
EXECUTE password_reset_attempts_statement;
DEALLOCATE PREPARE password_reset_attempts_statement;
