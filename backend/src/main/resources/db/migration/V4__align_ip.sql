
ALTER TABLE audit_logs
    ALTER COLUMN ip_address TYPE VARCHAR(255)
    USING ip_address::TEXT;



CREATE TABLE recruiter_profiles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    user_id UUID NOT NULL UNIQUE
        REFERENCES users(id) ON DELETE CASCADE,

    company_id UUID
        REFERENCES companies(id) ON DELETE SET NULL,

    designation VARCHAR(255),
    department VARCHAR(255),
    skills VARCHAR(1000),
    experience VARCHAR(100),
    portfolio_url VARCHAR(500),
    linkedin_url VARCHAR(500),

    verified BOOLEAN NOT NULL DEFAULT FALSE,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_recruiter_profiles_user_id
    ON recruiter_profiles(user_id);

CREATE INDEX idx_recruiter_profiles_company_id
    ON recruiter_profiles(company_id);


CREATE TABLE candidate_profiles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    user_id UUID NOT NULL UNIQUE
        REFERENCES users(id) ON DELETE CASCADE,

    headline VARCHAR(500),
    about TEXT,
    location VARCHAR(255),
    skills VARCHAR(1000),
    experience VARCHAR(100),
    education VARCHAR(1000),
    portfolio_url VARCHAR(500),
    github_url VARCHAR(500),
    linkedin_url VARCHAR(500),
    resume_url VARCHAR(500),

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_candidate_profiles_user_id
    ON candidate_profiles(user_id);


ALTER TABLE conversation_participants
    ADD COLUMN created_at TIMESTAMP NOT NULL
    DEFAULT CURRENT_TIMESTAMP;

