-- Add the column required by the company registration and dashboard APIs
-- without dropping or rewriting existing company records.
SET @company_industry_column_exists = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'companies'
      AND column_name = 'industry'
);

SET @company_industry_migration = IF(
    @company_industry_column_exists = 0,
    'ALTER TABLE companies ADD COLUMN industry VARCHAR(100) DEFAULT NULL AFTER type',
    'SELECT 1'
);

PREPARE company_industry_statement FROM @company_industry_migration;
EXECUTE company_industry_statement;
DEALLOCATE PREPARE company_industry_statement;
