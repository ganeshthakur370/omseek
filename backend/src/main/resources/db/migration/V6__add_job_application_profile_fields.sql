ALTER TABLE job_applications
    ADD COLUMN applicant_name VARCHAR(255),
    ADD COLUMN linkedin_url VARCHAR(500),
    ADD COLUMN github_url VARCHAR(500);
