-- =============================================================================
-- V12__boleto_issuer_and_account_type.sql
--
-- Adiciona as colunas issuer (emissor da conta, ex.: CEMIG, SABESP) e
-- account_type (tipo de conta, ex.: ENERGIA, AGUA, INTERNET) na tabela
-- boletos. Campos livres e opcionais, destinados aos boletos de contas
-- do dia a dia (energia, água, internet etc.), que não pertencem a uma
-- obra — separando-os dos boletos vinculados a obras.
--
-- Idempotente: spring.sql.init.mode=always roda a cada boot. Os guards
-- via INFORMATION_SCHEMA evitam erros se as colunas já existirem.
-- =============================================================================

-- 1) Adição da coluna issuer
SET @has_col = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'boletos'
      AND COLUMN_NAME = 'issuer');
SET @sql = IF(@has_col = 0,
    'ALTER TABLE boletos ADD COLUMN issuer VARCHAR(120) NULL',
    'DO 0'); PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2) Adição da coluna account_type
SET @has_col = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'boletos'
      AND COLUMN_NAME = 'account_type');
SET @sql = IF(@has_col = 0,
    'ALTER TABLE boletos ADD COLUMN account_type VARCHAR(60) NULL',
    'DO 0'); PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
