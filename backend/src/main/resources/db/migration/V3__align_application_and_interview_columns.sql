ALTER TABLE job_applications
    ADD COLUMN IF NOT EXISTS resume_url VARCHAR(500);

ALTER TABLE interviews
    ADD COLUMN IF NOT EXISTS title VARCHAR(255),
    ADD COLUMN IF NOT EXISTS description TEXT,
    ADD COLUMN IF NOT EXISTS candidate_id UUID,
    ADD COLUMN IF NOT EXISTS job_id UUID;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_interviews_candidate'
    ) THEN
        ALTER TABLE interviews
            ADD CONSTRAINT fk_interviews_candidate
            FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE SET NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_interviews_job'
    ) THEN
        ALTER TABLE interviews
            ADD CONSTRAINT fk_interviews_job
            FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE SET NULL;
    END IF;
END $$;

UPDATE interviews AS i
SET candidate_id = a.candidate_id,
    job_id = a.job_id,
    title = COALESCE(i.title, j.title)
FROM job_applications AS a
JOIN jobs AS j ON j.id = a.job_id
WHERE i.application_id = a.id;

UPDATE interviews
SET title = 'Interview'
WHERE title IS NULL;

CREATE INDEX IF NOT EXISTS idx_interviews_interviewer_id ON interviews(interviewer_id);
CREATE INDEX IF NOT EXISTS idx_interviews_candidate_id ON interviews(candidate_id);
CREATE INDEX IF NOT EXISTS idx_interviews_status ON interviews(status);
CREATE INDEX IF NOT EXISTS idx_interviews_scheduled_at ON interviews(scheduled_at);
