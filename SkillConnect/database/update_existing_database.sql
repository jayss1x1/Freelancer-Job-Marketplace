USE skillconnect;
-- Safe to re-run: add missing columns only.
SET @has_picture=(SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='freelancer_profiles' AND COLUMN_NAME='profile_picture');
SET @sql=IF(@has_picture=0, 'ALTER TABLE freelancer_profiles ADD COLUMN profile_picture VARCHAR(1000) NULL, 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @has_resume=(SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='freelancer_profiles' AND COLUMN_NAME='resume_url');
SET @sql=IF(@has_resume=0, 'ALTER TABLE freelancer_profiles ADD COLUMN resume_url VARCHAR(1000) NULL, 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @has_portfolio=(SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='freelancer_profiles' AND COLUMN_NAME='portfolio_url');
SET @sql=IF(@has_portfolio=0, 'ALTER TABLE freelancer_profiles ADD COLUMN portfolio_url VARCHAR(1000) NULL, 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @has_app_resume=(SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='applications' AND COLUMN_NAME='resume_url');
SET @sql=IF(@has_app_resume=0, 'ALTER TABLE applications ADD COLUMN resume_url VARCHAR(1000) NULL, 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @has_education=(SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='freelancer_profiles' AND COLUMN_NAME='education');
SET @sql=IF(@has_education=0, 'ALTER TABLE freelancer_profiles ADD COLUMN education TEXT', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
