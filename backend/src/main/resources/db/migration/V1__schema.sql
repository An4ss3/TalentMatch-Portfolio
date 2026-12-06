-- TalentMatch schema (SQL Server). All timestamps are UTC (DATETIME2).
-- Foreign keys use NO ACTION: deletions are guarded by the services (409 Conflict).

CREATE TABLE users (
    id            BIGINT IDENTITY(1,1) NOT NULL,
    email         NVARCHAR(150) NOT NULL,
    password_hash NVARCHAR(100) NOT NULL,
    first_name    NVARCHAR(60)  NOT NULL,
    last_name     NVARCHAR(60)  NOT NULL,
    phone         NVARCHAR(30)  NULL,
    role          NVARCHAR(20)  NOT NULL,
    active        BIT           NOT NULL CONSTRAINT df_users_active DEFAULT 1,
    created_at    DATETIME2(6)  NOT NULL,
    updated_at    DATETIME2(6)  NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'RECRUITER', 'CANDIDATE'))
);

CREATE TABLE candidate_profiles (
    id               BIGINT IDENTITY(1,1) NOT NULL,
    user_id          BIGINT         NOT NULL,
    headline         NVARCHAR(150)  NULL,
    summary          NVARCHAR(2000) NULL,
    skills           NVARCHAR(500)  NULL,
    years_experience INT            NULL,
    education_level  NVARCHAR(20)   NULL,
    city             NVARCHAR(80)   NULL,
    linkedin_url     NVARCHAR(255)  NULL,
    updated_at       DATETIME2(6)   NOT NULL,
    CONSTRAINT pk_candidate_profiles PRIMARY KEY (id),
    CONSTRAINT uq_candidate_profiles_user UNIQUE (user_id),
    CONSTRAINT fk_candidate_profiles_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_candidate_profiles_experience CHECK (years_experience BETWEEN 0 AND 60),
    CONSTRAINT ck_candidate_profiles_education CHECK (education_level IN
        ('BAC', 'BAC_PLUS_2', 'BAC_PLUS_3', 'BAC_PLUS_5', 'DOCTORATE'))
);

CREATE TABLE job_offers (
    id            BIGINT IDENTITY(1,1) NOT NULL,
    reference     NVARCHAR(20)   NOT NULL,
    title         NVARCHAR(150)  NOT NULL,
    description   NVARCHAR(4000) NOT NULL,
    department    NVARCHAR(80)   NULL,
    location      NVARCHAR(80)   NOT NULL,
    contract_type NVARCHAR(20)   NOT NULL,
    work_mode     NVARCHAR(20)   NOT NULL,
    salary_min    INT            NULL,
    salary_max    INT            NULL,
    positions     INT            NOT NULL CONSTRAINT df_job_offers_positions DEFAULT 1,
    deadline      DATE           NULL,
    status        NVARCHAR(20)   NOT NULL,
    published_at  DATETIME2(6)   NULL,
    recruiter_id  BIGINT         NOT NULL,
    created_at    DATETIME2(6)   NOT NULL,
    updated_at    DATETIME2(6)   NOT NULL,
    CONSTRAINT pk_job_offers PRIMARY KEY (id),
    CONSTRAINT uq_job_offers_reference UNIQUE (reference),
    CONSTRAINT fk_job_offers_recruiter FOREIGN KEY (recruiter_id) REFERENCES users (id),
    CONSTRAINT ck_job_offers_contract CHECK (contract_type IN ('CDI', 'CDD', 'INTERNSHIP', 'FREELANCE')),
    CONSTRAINT ck_job_offers_work_mode CHECK (work_mode IN ('ONSITE', 'HYBRID', 'REMOTE')),
    CONSTRAINT ck_job_offers_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'CLOSED')),
    CONSTRAINT ck_job_offers_positions CHECK (positions >= 1),
    CONSTRAINT ck_job_offers_salary CHECK (
        (salary_min IS NULL OR salary_min >= 0) AND (salary_max IS NULL OR salary_max >= 0)
        AND (salary_min IS NULL OR salary_max IS NULL OR salary_min <= salary_max)),
    CONSTRAINT ck_job_offers_published CHECK (status = 'DRAFT' OR published_at IS NOT NULL)
);
CREATE INDEX ix_job_offers_status ON job_offers (status);
CREATE INDEX ix_job_offers_recruiter ON job_offers (recruiter_id);

CREATE TABLE applications (
    id           BIGINT IDENTITY(1,1) NOT NULL,
    candidate_id BIGINT         NOT NULL,
    job_offer_id BIGINT         NOT NULL,
    cover_letter NVARCHAR(4000) NULL,
    status       NVARCHAR(20)   NOT NULL,
    submitted_at DATETIME2(6)   NOT NULL,
    updated_at   DATETIME2(6)   NOT NULL,
    version      BIGINT         NOT NULL CONSTRAINT df_applications_version DEFAULT 0,
    CONSTRAINT pk_applications PRIMARY KEY (id),
    CONSTRAINT uq_applications_candidate_job UNIQUE (candidate_id, job_offer_id),
    CONSTRAINT fk_applications_candidate FOREIGN KEY (candidate_id) REFERENCES users (id),
    CONSTRAINT fk_applications_job_offer FOREIGN KEY (job_offer_id) REFERENCES job_offers (id),
    CONSTRAINT ck_applications_status CHECK (status IN
        ('SUBMITTED', 'IN_REVIEW', 'INTERVIEW', 'ACCEPTED', 'REJECTED', 'WITHDRAWN'))
);
CREATE INDEX ix_applications_job_status ON applications (job_offer_id, status);
CREATE INDEX ix_applications_submitted ON applications (submitted_at);

CREATE TABLE application_status_history (
    id             BIGINT IDENTITY(1,1) NOT NULL,
    application_id BIGINT         NOT NULL,
    from_status    NVARCHAR(20)   NULL,
    to_status      NVARCHAR(20)   NOT NULL,
    comment        NVARCHAR(1000) NULL,
    changed_by     BIGINT         NOT NULL,
    changed_at     DATETIME2(6)   NOT NULL,
    CONSTRAINT pk_application_status_history PRIMARY KEY (id),
    CONSTRAINT fk_status_history_application FOREIGN KEY (application_id) REFERENCES applications (id),
    CONSTRAINT fk_status_history_changed_by FOREIGN KEY (changed_by) REFERENCES users (id),
    CONSTRAINT ck_status_history_from CHECK (from_status IN
        ('SUBMITTED', 'IN_REVIEW', 'INTERVIEW', 'ACCEPTED', 'REJECTED', 'WITHDRAWN')),
    CONSTRAINT ck_status_history_to CHECK (to_status IN
        ('SUBMITTED', 'IN_REVIEW', 'INTERVIEW', 'ACCEPTED', 'REJECTED', 'WITHDRAWN'))
);
CREATE INDEX ix_status_history_application ON application_status_history (application_id, changed_at);

CREATE TABLE interviews (
    id               BIGINT IDENTITY(1,1) NOT NULL,
    application_id   BIGINT         NOT NULL,
    interviewer_id   BIGINT         NOT NULL,
    scheduled_at     DATETIME2(6)   NOT NULL,
    duration_minutes INT            NOT NULL,
    type             NVARCHAR(20)   NOT NULL,
    location_or_link NVARCHAR(255)  NULL,
    status           NVARCHAR(20)   NOT NULL,
    rating           INT            NULL,
    feedback         NVARCHAR(2000) NULL,
    created_at       DATETIME2(6)   NOT NULL,
    updated_at       DATETIME2(6)   NOT NULL,
    CONSTRAINT pk_interviews PRIMARY KEY (id),
    CONSTRAINT fk_interviews_application FOREIGN KEY (application_id) REFERENCES applications (id),
    CONSTRAINT fk_interviews_interviewer FOREIGN KEY (interviewer_id) REFERENCES users (id),
    CONSTRAINT ck_interviews_duration CHECK (duration_minutes BETWEEN 15 AND 240),
    CONSTRAINT ck_interviews_type CHECK (type IN ('ONSITE', 'VIDEO', 'PHONE')),
    CONSTRAINT ck_interviews_status CHECK (status IN ('SCHEDULED', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT ck_interviews_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT ck_interviews_completed CHECK (status <> 'COMPLETED' OR (rating IS NOT NULL AND feedback IS NOT NULL))
);
CREATE INDEX ix_interviews_application ON interviews (application_id);
CREATE INDEX ix_interviews_interviewer_time ON interviews (interviewer_id, scheduled_at);

CREATE TABLE notifications (
    id           BIGINT IDENTITY(1,1) NOT NULL,
    recipient_id BIGINT        NOT NULL,
    type         NVARCHAR(40)  NOT NULL,
    message      NVARCHAR(500) NOT NULL,
    link         NVARCHAR(255) NULL,
    is_read      BIT           NOT NULL CONSTRAINT df_notifications_is_read DEFAULT 0,
    created_at   DATETIME2(6)  NOT NULL,
    CONSTRAINT pk_notifications PRIMARY KEY (id),
    CONSTRAINT fk_notifications_recipient FOREIGN KEY (recipient_id) REFERENCES users (id),
    CONSTRAINT ck_notifications_type CHECK (type IN ('APPLICATION_SUBMITTED', 'APPLICATION_STATUS_CHANGED',
        'INTERVIEW_SCHEDULED', 'INTERVIEW_RESCHEDULED', 'INTERVIEW_CANCELLED'))
);
CREATE INDEX ix_notifications_recipient ON notifications (recipient_id, is_read, created_at);

CREATE TABLE audit_logs (
    id          BIGINT IDENTITY(1,1) NOT NULL,
    actor_id    BIGINT         NULL,
    action      NVARCHAR(50)   NOT NULL,
    entity_type NVARCHAR(50)   NOT NULL,
    entity_id   BIGINT         NULL,
    details     NVARCHAR(1000) NULL,
    created_at  DATETIME2(6)   NOT NULL,
    CONSTRAINT pk_audit_logs PRIMARY KEY (id),
    CONSTRAINT fk_audit_logs_actor FOREIGN KEY (actor_id) REFERENCES users (id)
);
CREATE INDEX ix_audit_logs_created ON audit_logs (created_at);
