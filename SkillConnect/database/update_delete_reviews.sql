USE skillconnect;

-- SkillConnect migration for an EXISTING database.
-- Run this script ONCE. It preserves existing client-to-freelancer reviews
-- and allows each project participant to submit one review.

-- Step 1: Drop the existing job_id foreign key before replacing its unique index.
SET @reviews_job_fk = (
    SELECT CONSTRAINT_NAME
    FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'reviews'
      AND COLUMN_NAME = 'job_id'
      AND REFERENCED_TABLE_NAME = 'jobs'
    LIMIT 1
);

SET @drop_reviews_job_fk = IF(
    @reviews_job_fk IS NULL,
    'SELECT 1',
    CONCAT('ALTER TABLE reviews DROP FOREIGN KEY `', @reviews_job_fk, '`')
);
PREPARE reviews_fk_stmt FROM @drop_reviews_job_fk;
EXECUTE reviews_fk_stmt;
DEALLOCATE PREPARE reviews_fk_stmt;

-- Step 2: Replace the old unique index on job_id with a normal index.
ALTER TABLE reviews DROP INDEX job_id;
ALTER TABLE reviews ADD INDEX idx_reviews_job_id (job_id);

-- Step 3: Add explicit reviewer/recipient fields and timestamp.
ALTER TABLE reviews
    ADD COLUMN reviewer_id BIGINT NULL,
    ADD COLUMN reviewee_id BIGINT NULL,
    ADD COLUMN created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;

-- Step 4: Preserve existing reviews as client -> freelancer reviews.
UPDATE reviews
SET reviewer_id = client_id,
    reviewee_id = freelancer_id
WHERE reviewer_id IS NULL OR reviewee_id IS NULL;

ALTER TABLE reviews
    MODIFY reviewer_id BIGINT NOT NULL,
    MODIFY reviewee_id BIGINT NOT NULL,
    ADD UNIQUE KEY uq_review_job_reviewer (job_id, reviewer_id),
    ADD CONSTRAINT fk_reviews_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(id),
    ADD CONSTRAINT fk_reviews_reviewee FOREIGN KEY (reviewee_id) REFERENCES users(id);

-- Step 5: Restore the job relationship and keep cascade deletion behavior.
ALTER TABLE reviews
    ADD CONSTRAINT fk_reviews_job
    FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE;
