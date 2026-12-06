-- TalentMatch demo data. Dates are relative to the migration time so that
-- dashboards (last 6 months) and upcoming interviews stay meaningful.
-- All accounts share the demo password "Demo@2026" (stored as a BCrypt hash only).

DECLARE @now   DATETIME2(6)  = SYSUTCDATETIME();
DECLARE @today DATETIME2(6)  = CAST(CAST(@now AS DATE) AS DATETIME2(6));
DECLARE @pwd   NVARCHAR(100) = N'$2a$10$8Nxn2XYgS9eBnlyTTnG9v.E4492Bs4.sqwX7mx4sFzAglTX9ScOU2';

-- ---------------------------------------------------------------- users
SET IDENTITY_INSERT users ON;
INSERT INTO users (id, email, password_hash, first_name, last_name, phone, role, active, created_at, updated_at)
SELECT v.id, v.email, @pwd, v.fn, v.ln, v.phone, v.role, v.active, DATEADD(DAY, -v.d, @now), DATEADD(DAY, -v.d, @now)
FROM (VALUES
    (1,  N'admin@talentmatch.local',       N'Amina',   N'El Idrissi', N'+212 600 000 001', N'ADMIN',     1, 210),
    (2,  N'sara.benali@talentmatch.local', N'Sara',    N'Benali',     N'+212 600 000 002', N'RECRUITER', 1, 200),
    (3,  N'karim.haddad@talentmatch.local',N'Karim',   N'Haddad',     N'+212 600 000 003', N'RECRUITER', 1, 200),
    (4,  N'lina.moreau@talentmatch.local', N'Lina',    N'Moreau',     N'+212 600 000 004', N'RECRUITER', 1, 195),
    (5,  N'yassine.amrani@mail.local',     N'Yassine', N'Amrani',     N'+212 611 000 005', N'CANDIDATE', 1, 185),
    (6,  N'salma.ouazzani@mail.local',     N'Salma',   N'Ouazzani',   N'+212 611 000 006', N'CANDIDATE', 1, 180),
    (7,  N'omar.tazi@mail.local',          N'Omar',    N'Tazi',       NULL,                N'CANDIDATE', 1, 178),
    (8,  N'imane.chraibi@mail.local',      N'Imane',   N'Chraibi',    N'+212 611 000 008', N'CANDIDATE', 1, 176),
    (9,  N'mehdi.alaoui@mail.local',       N'Mehdi',   N'Alaoui',     N'+212 611 000 009', N'CANDIDATE', 1, 170),
    (10, N'hiba.bennani@mail.local',       N'Hiba',    N'Bennani',    NULL,                N'CANDIDATE', 1, 168),
    (11, N'youssef.kettani@mail.local',    N'Youssef', N'Kettani',    N'+212 611 000 011', N'CANDIDATE', 1, 165),
    (12, N'nora.fassi@mail.local',         N'Nora',    N'Fassi',      N'+212 611 000 012', N'CANDIDATE', 1, 150),
    (13, N'adam.berrada@mail.local',       N'Adam',    N'Berrada',    N'+212 611 000 013', N'CANDIDATE', 1, 140),
    (14, N'rania.lahlou@mail.local',       N'Rania',   N'Lahlou',     N'+212 611 000 014', N'CANDIDATE', 0, 120)
) AS v (id, email, fn, ln, phone, role, active, d);
SET IDENTITY_INSERT users OFF;

-- ---------------------------------------------------------------- candidate profiles
INSERT INTO candidate_profiles (user_id, headline, summary, skills, years_experience, education_level, city, linkedin_url, updated_at)
VALUES
    (5,  N'Full-stack Java developer', N'Six years building Spring applications for banking clients.', N'Java, Spring Boot, Angular, SQL', 6, N'BAC_PLUS_5', N'Casablanca', N'https://www.linkedin.com/in/yassine-amrani', @now),
    (6,  N'Front-end engineer', N'Angular and TypeScript specialist, design systems.', N'Angular, TypeScript, RxJS, SCSS', 4, N'BAC_PLUS_5', N'Rabat', NULL, @now),
    (7,  N'Cloud and DevOps engineer', N'CI/CD pipelines, containers and monitoring.', N'Docker, Kubernetes, Azure, Terraform', 5, N'BAC_PLUS_5', N'Casablanca', NULL, @now),
    (8,  N'Data analyst', N'Reporting and dashboards for retail.', N'SQL, Power BI, Python, Excel', 3, N'BAC_PLUS_3', N'Marrakech', NULL, @now),
    (9,  N'Software engineer', N'Back-end developer with QA background.', N'Java, Selenium, JUnit, SQL', 4, N'BAC_PLUS_5', N'Tangier', NULL, @now),
    (10, N'HR and talent acquisition', N'Recruitment coordination and onboarding.', N'Recruiting, Onboarding, Excel', 2, N'BAC_PLUS_3', N'Rabat', NULL, @now),
    (11, N'Security analyst', N'SOC analyst, incident response.', N'SIEM, Network security, Python', 3, N'BAC_PLUS_5', N'Casablanca', NULL, @now),
    (12, N'Product designer', N'UX research and UI design for mobile apps.', N'Figma, UX research, Prototyping', 5, N'BAC_PLUS_5', N'Casablanca', N'https://www.linkedin.com/in/nora-fassi', @now),
    (13, N'Junior developer', N'Recent graduate, internships in web development.', N'JavaScript, Angular, Java', 1, N'BAC_PLUS_3', N'Fes', NULL, @now),
    (14, N'Marketing specialist', N'Digital campaigns and social media.', N'SEO, Google Ads, Content', 2, N'BAC_PLUS_3', N'Rabat', NULL, @now);

-- ---------------------------------------------------------------- job offers
SET IDENTITY_INSERT job_offers ON;
INSERT INTO job_offers (id, reference, title, description, department, location, contract_type, work_mode,
                        salary_min, salary_max, positions, deadline, status, published_at, recruiter_id, created_at, updated_at)
SELECT v.id, v.ref, v.title, v.descr, v.dept, v.loc, v.ct, v.wm, v.smin, v.smax, v.pos,
       CASE WHEN v.dl IS NULL THEN NULL ELSE CAST(DATEADD(DAY, v.dl, @now) AS DATE) END,
       v.status,
       CASE WHEN v.pub IS NULL THEN NULL ELSE DATEADD(DAY, -v.pub, @now) END,
       v.rec,
       DATEADD(DAY, -ISNULL(v.pub + 3, 4), @now),
       DATEADD(DAY, -ISNULL(v.pub, 2), @now)
FROM (VALUES
    (1,  N'JOB-2026-0001', N'Senior Java Developer', N'Design and build Spring Boot services for our recruitment and HR products. Mentor junior developers and take part in architecture decisions.', N'Engineering', N'Casablanca', N'CDI', N'HYBRID', 18000, 25000, 2, 30, N'PUBLISHED', 170, 2),
    (2,  N'JOB-2026-0002', N'Angular Front-End Developer', N'Build responsive Angular interfaces with Angular Material, write unit tests and work closely with designers.', N'Engineering', N'Rabat', N'CDI', N'REMOTE', 14000, 20000, 1, 20, N'PUBLISHED', 150, 2),
    (3,  N'JOB-2026-0003', N'DevOps Engineer', N'Operate CI/CD pipelines, container platforms and monitoring for production systems.', N'Infrastructure', N'Casablanca', N'CDI', N'ONSITE', 17000, 24000, 1, -10, N'PUBLISHED', 120, 2),
    (4,  N'JOB-2026-0004', N'Data Analyst', N'Produce dashboards and analyses for sales and operations teams.', N'Data', N'Marrakech', N'CDD', N'HYBRID', 12000, 16000, 1, -40, N'CLOSED', 175, 3),
    (5,  N'JOB-2026-0005', N'HR Assistant', N'Support the HR team with recruitment logistics, onboarding and employee records.', N'Human Resources', N'Rabat', N'CDD', N'ONSITE', 7000, 9000, 1, 45, N'PUBLISHED', 90, 3),
    (6,  N'JOB-2026-0006', N'Digital Marketing Intern', N'Six-month internship: social media campaigns, SEO and reporting.', N'Marketing', N'Casablanca', N'INTERNSHIP', N'HYBRID', 3000, 4000, 3, 15, N'PUBLISHED', 60, 3),
    (7,  N'JOB-2026-0007', N'QA Automation Engineer', N'Automate functional and regression tests for web applications.', N'Engineering', N'Tangier', N'CDI', N'HYBRID', 13000, 18000, 1, -60, N'CLOSED', 165, 4),
    (8,  N'JOB-2026-0008', N'UX/UI Designer', N'Freelance mission to redesign the candidate portal: research, wireframes and UI kit.', N'Product', N'Remote', N'FREELANCE', N'REMOTE', 10000, 15000, 1, 25, N'PUBLISHED', 45, 4),
    (9,  N'JOB-2026-0009', N'Cybersecurity Analyst', N'Monitor security events, handle incidents and improve security controls.', N'Infrastructure', N'Casablanca', N'CDI', N'ONSITE', 16000, 23000, 1, 60, N'PUBLISHED', 30, 4),
    (10, N'JOB-2026-0010', N'IT Project Manager', N'Lead software delivery projects, budgets and stakeholder communication.', N'PMO', N'Rabat', N'CDI', N'HYBRID', 20000, 28000, 1, -20, N'CLOSED', 140, 2),
    (11, N'JOB-2026-0011', N'Mobile Developer (Flutter)', N'Build the TalentMatch mobile companion app for candidates.', N'Engineering', N'Casablanca', N'CDI', N'HYBRID', NULL, NULL, 1, 40, N'DRAFT', NULL, 3),
    (12, N'JOB-2026-0012', N'Business Analyst', N'Gather requirements and model business processes for finance projects.', N'Finance', N'Fes', N'CDD', N'ONSITE', 11000, 15000, 1, NULL, N'DRAFT', NULL, 4)
) AS v (id, ref, title, descr, dept, loc, ct, wm, smin, smax, pos, dl, status, pub, rec);
SET IDENTITY_INSERT job_offers OFF;

-- ---------------------------------------------------------------- applications
-- d = days since submission. updated_at is recomputed from the history below.
SET IDENTITY_INSERT applications ON;
INSERT INTO applications (id, candidate_id, job_offer_id, cover_letter, status, submitted_at, updated_at, version)
SELECT v.id, v.cand, v.job, N'I am very interested in this position and believe my experience matches your needs.',
       v.status, DATEADD(DAY, -v.d, @now), DATEADD(DAY, -v.d, @now), 0
FROM (VALUES
    (1, 5, 4, N'ACCEPTED', 170),  (2, 6, 4, N'REJECTED', 168),   (3, 7, 4, N'REJECTED', 165),   (4, 8, 4, N'WITHDRAWN', 160),
    (5, 9, 7, N'ACCEPTED', 160),  (6, 10, 7, N'REJECTED', 158),  (7, 11, 7, N'REJECTED', 155),
    (8, 12, 10, N'ACCEPTED', 135),(9, 5, 10, N'REJECTED', 132),  (10, 13, 10, N'WITHDRAWN', 130),
    (11, 6, 1, N'ACCEPTED', 150), (12, 7, 1, N'INTERVIEW', 100), (13, 8, 1, N'IN_REVIEW', 60),  (14, 9, 1, N'REJECTED', 120),
    (15, 10, 1, N'SUBMITTED', 10),(16, 11, 1, N'INTERVIEW', 25), (17, 14, 1, N'WITHDRAWN', 110),
    (18, 5, 2, N'INTERVIEW', 40), (19, 12, 2, N'IN_REVIEW', 35), (20, 13, 2, N'SUBMITTED', 8),  (21, 9, 2, N'REJECTED', 90),
    (22, 7, 3, N'INTERVIEW', 80), (23, 10, 3, N'IN_REVIEW', 50), (24, 11, 3, N'REJECTED', 70),  (25, 13, 3, N'SUBMITTED', 15),
    (26, 6, 5, N'IN_REVIEW', 30), (27, 8, 5, N'SUBMITTED', 5),   (28, 14, 5, N'REJECTED', 75),
    (29, 12, 6, N'ACCEPTED', 55), (30, 13, 6, N'INTERVIEW', 40), (31, 5, 6, N'SUBMITTED', 3),   (32, 9, 6, N'WITHDRAWN', 20), (33, 11, 6, N'IN_REVIEW', 12),
    (34, 10, 8, N'SUBMITTED', 6), (35, 6, 8, N'IN_REVIEW', 20),  (36, 7, 8, N'SUBMITTED', 2),
    (37, 8, 9, N'INTERVIEW', 25), (38, 12, 9, N'SUBMITTED', 4),  (39, 5, 9, N'REJECTED', 18),   (40, 9, 9, N'SUBMITTED', 1)
) AS v (id, cand, job, status, d);
SET IDENTITY_INSERT applications OFF;

-- ---------------------------------------------------------------- interviews
-- d = day offset from today (negative = past), h = hour (UTC). Interviewer = offer's recruiter.
SET IDENTITY_INSERT interviews ON;
INSERT INTO interviews (id, application_id, interviewer_id, scheduled_at, duration_minutes, type, location_or_link,
                        status, rating, feedback, created_at, updated_at)
SELECT v.id, v.app, j.recruiter_id, s.at, v.dur, v.type,
       CASE v.type WHEN N'VIDEO' THEN N'https://meet.talentmatch.local/room-' + CAST(v.id AS NVARCHAR(10))
                   WHEN N'ONSITE' THEN N'Head office, meeting room 2' ELSE NULL END,
       v.status, v.rating, v.feedback,
       c.created,
       CASE WHEN v.status = N'COMPLETED' THEN DATEADD(HOUR, 2, s.at) ELSE c.created END
FROM (VALUES
    (1, 1, -165, 10, 60, N'ONSITE', N'COMPLETED', 5, N'Excellent analytical skills, strong SQL.'),
    (2, 5, -155, 14, 60, N'VIDEO',  N'COMPLETED', 4, N'Solid automation experience.'),
    (3, 8, -130, 10, 60, N'ONSITE', N'COMPLETED', 5, N'Great leadership and planning.'),
    (4, 11, -140, 11, 60, N'VIDEO', N'COMPLETED', 4, N'Good Java fundamentals, team player.'),
    (5, 29, -50, 15, 45, N'PHONE',  N'COMPLETED', 5, N'Creative and motivated.'),
    (6, 2, -163, 14, 45, N'VIDEO',  N'COMPLETED', 2, N'Limited experience with BI tools.'),
    (7, 7, -150, 10, 60, N'ONSITE', N'COMPLETED', 2, N'Profile closer to security than QA.'),
    (8, 9, -127, 11, 60, N'VIDEO',  N'COMPLETED', 3, N'Strong technically, little project management experience.'),
    (9, 24, -62, 10, 60, N'ONSITE', N'COMPLETED', 2, N'Not enough hands-on Kubernetes experience.'),
    (10, 12, -90, 10, 60, N'VIDEO', N'COMPLETED', 4, N'Good first technical interview.'),
    (11, 12, 3, 10, 90, N'ONSITE',  N'SCHEDULED', NULL, NULL),
    (12, 16, 2, 14, 60, N'VIDEO',   N'SCHEDULED', NULL, NULL),
    (13, 18, -30, 11, 60, N'VIDEO', N'COMPLETED', 3, N'Good Angular knowledge; second round needed.'),
    (14, 22, -70, 10, 60, N'ONSITE',N'CANCELLED', NULL, NULL),
    (15, 22, 5, 15, 60, N'ONSITE',  N'SCHEDULED', NULL, NULL),
    (16, 30, 1, 11, 30, N'PHONE',   N'SCHEDULED', NULL, NULL),
    (17, 37, 4, 10, 60, N'VIDEO',   N'SCHEDULED', NULL, NULL)
) AS v (id, app, d, h, dur, type, status, rating, feedback)
JOIN applications a ON a.id = v.app
JOIN job_offers j ON j.id = a.job_offer_id
CROSS APPLY (SELECT DATEADD(HOUR, v.h, DATEADD(DAY, v.d, @today)) AS at) s
CROSS APPLY (SELECT LEAST(DATEADD(DAY, -2, s.at), DATEADD(HOUR, -1, @now)) AS created) c;
SET IDENTITY_INSERT interviews OFF;

-- ---------------------------------------------------------------- status history
-- Derived from each application's final status so that history and status always agree.
-- 1) submission (by the candidate)
INSERT INTO application_status_history (application_id, from_status, to_status, comment, changed_by, changed_at)
SELECT a.id, NULL, N'SUBMITTED', NULL, a.candidate_id, a.submitted_at FROM applications a;

-- 2) review started (by the recruiter), for every status that went through review
INSERT INTO application_status_history (application_id, from_status, to_status, comment, changed_by, changed_at)
SELECT a.id, N'SUBMITTED', N'IN_REVIEW', NULL, j.recruiter_id, DATEADD(DAY, 2, a.submitted_at)
FROM applications a JOIN job_offers j ON j.id = a.job_offer_id
WHERE a.status IN (N'IN_REVIEW', N'INTERVIEW', N'ACCEPTED', N'REJECTED');

-- 3) first interview scheduled -> INTERVIEW (same time as the first interview creation)
INSERT INTO application_status_history (application_id, from_status, to_status, comment, changed_by, changed_at)
SELECT a.id, N'IN_REVIEW', N'INTERVIEW', N'First interview scheduled', j.recruiter_id,
       (SELECT MIN(i.created_at) FROM interviews i WHERE i.application_id = a.id)
FROM applications a JOIN job_offers j ON j.id = a.job_offer_id
WHERE EXISTS (SELECT 1 FROM interviews i WHERE i.application_id = a.id);

-- 4) decision after interviews (accepted / rejected), one day after the last completed interview
INSERT INTO application_status_history (application_id, from_status, to_status, comment, changed_by, changed_at)
SELECT a.id, N'INTERVIEW', a.status,
       CASE a.status WHEN N'ACCEPTED' THEN N'Offer accepted by the hiring team'
                     ELSE N'Profile does not match the final requirements' END,
       j.recruiter_id,
       DATEADD(DAY, 1, (SELECT MAX(i.scheduled_at) FROM interviews i WHERE i.application_id = a.id AND i.status = N'COMPLETED'))
FROM applications a JOIN job_offers j ON j.id = a.job_offer_id
WHERE a.status IN (N'ACCEPTED', N'REJECTED')
  AND EXISTS (SELECT 1 FROM interviews i WHERE i.application_id = a.id);

-- 5) rejected during review (no interview)
INSERT INTO application_status_history (application_id, from_status, to_status, comment, changed_by, changed_at)
SELECT a.id, N'IN_REVIEW', N'REJECTED', N'Experience does not match the position', j.recruiter_id, DATEADD(DAY, 5, a.submitted_at)
FROM applications a JOIN job_offers j ON j.id = a.job_offer_id
WHERE a.status = N'REJECTED' AND NOT EXISTS (SELECT 1 FROM interviews i WHERE i.application_id = a.id);

-- 6) withdrawn by the candidate before review
INSERT INTO application_status_history (application_id, from_status, to_status, comment, changed_by, changed_at)
SELECT a.id, N'SUBMITTED', N'WITHDRAWN', N'Accepted another offer', a.candidate_id, DATEADD(DAY, 3, a.submitted_at)
FROM applications a WHERE a.status = N'WITHDRAWN';

UPDATE a SET updated_at = h.last_change
FROM applications a
JOIN (SELECT application_id, MAX(changed_at) AS last_change FROM application_status_history GROUP BY application_id) h
  ON h.application_id = a.id;

-- ---------------------------------------------------------------- notifications
INSERT INTO notifications (recipient_id, type, message, link, is_read, created_at)
VALUES
    (2, N'APPLICATION_SUBMITTED', N'Hiba Bennani applied to JOB-2026-0001 Senior Java Developer', N'/applications/15', 0, DATEADD(DAY, -10, @now)),
    (2, N'APPLICATION_SUBMITTED', N'Adam Berrada applied to JOB-2026-0002 Angular Front-End Developer', N'/applications/20', 0, DATEADD(DAY, -8, @now)),
    (3, N'APPLICATION_SUBMITTED', N'Imane Chraibi applied to JOB-2026-0005 HR Assistant', N'/applications/27', 0, DATEADD(DAY, -5, @now)),
    (3, N'APPLICATION_SUBMITTED', N'Yassine Amrani applied to JOB-2026-0006 Digital Marketing Intern', N'/applications/31', 1, DATEADD(DAY, -3, @now)),
    (4, N'APPLICATION_SUBMITTED', N'Mehdi Alaoui applied to JOB-2026-0009 Cybersecurity Analyst', N'/applications/40', 0, DATEADD(DAY, -1, @now)),
    (5, N'APPLICATION_STATUS_CHANGED', N'Your application to JOB-2026-0009 Cybersecurity Analyst was rejected', N'/applications/39', 0, DATEADD(DAY, -13, @now)),
    (5, N'INTERVIEW_SCHEDULED', N'Interview scheduled for JOB-2026-0002 Angular Front-End Developer', N'/applications/18', 1, DATEADD(DAY, -32, @now)),
    (7, N'INTERVIEW_SCHEDULED', N'Second interview scheduled for JOB-2026-0001 Senior Java Developer', N'/applications/12', 0, DATEADD(DAY, -1, @now)),
    (7, N'INTERVIEW_CANCELLED', N'Your interview for JOB-2026-0003 DevOps Engineer was cancelled', N'/applications/22', 1, DATEADD(DAY, -71, @now)),
    (11, N'INTERVIEW_SCHEDULED', N'Interview scheduled for JOB-2026-0001 Senior Java Developer', N'/applications/16', 0, DATEADD(DAY, -1, @now)),
    (12, N'APPLICATION_STATUS_CHANGED', N'Your application to JOB-2026-0006 Digital Marketing Intern was accepted', N'/applications/29', 1, DATEADD(DAY, -49, @now)),
    (13, N'INTERVIEW_SCHEDULED', N'Phone interview scheduled for JOB-2026-0006 Digital Marketing Intern', N'/applications/30', 0, DATEADD(HOUR, -20, @now)),
    (8, N'INTERVIEW_SCHEDULED', N'Interview scheduled for JOB-2026-0009 Cybersecurity Analyst', N'/applications/37', 0, DATEADD(HOUR, -30, @now));

-- ---------------------------------------------------------------- audit log (actions outside the application workflow)
INSERT INTO audit_logs (actor_id, action, entity_type, entity_id, details, created_at)
VALUES
    (1, N'USER_CREATED', N'User', 2, N'Recruiter account created', DATEADD(DAY, -200, @now)),
    (1, N'USER_CREATED', N'User', 3, N'Recruiter account created', DATEADD(DAY, -200, @now)),
    (1, N'USER_CREATED', N'User', 4, N'Recruiter account created', DATEADD(DAY, -195, @now)),
    (2, N'JOB_PUBLISHED', N'JobOffer', 1, N'JOB-2026-0001', DATEADD(DAY, -170, @now)),
    (3, N'JOB_PUBLISHED', N'JobOffer', 4, N'JOB-2026-0004', DATEADD(DAY, -175, @now)),
    (4, N'JOB_PUBLISHED', N'JobOffer', 7, N'JOB-2026-0007', DATEADD(DAY, -165, @now)),
    (2, N'JOB_PUBLISHED', N'JobOffer', 10, N'JOB-2026-0010', DATEADD(DAY, -140, @now)),
    (3, N'JOB_CLOSED', N'JobOffer', 4, N'JOB-2026-0004', DATEADD(DAY, -40, @now)),
    (4, N'JOB_CLOSED', N'JobOffer', 7, N'JOB-2026-0007', DATEADD(DAY, -60, @now)),
    (2, N'JOB_CLOSED', N'JobOffer', 10, N'JOB-2026-0010', DATEADD(DAY, -20, @now)),
    (3, N'JOB_CREATED', N'JobOffer', 11, N'JOB-2026-0011 (draft)', DATEADD(DAY, -4, @now)),
    (2, N'INTERVIEW_CANCELLED', N'Interview', 14, N'Interviewer unavailable', DATEADD(DAY, -71, @now)),
    (2, N'INTERVIEW_SCHEDULED', N'Interview', 11, N'Second round', DATEADD(DAY, -1, @now)),
    (3, N'INTERVIEW_COMPLETED', N'Interview', 5, N'Rating 5/5', DATEADD(DAY, -50, @now)),
    (1, N'USER_DEACTIVATED', N'User', 14, N'Account deactivated on candidate request', DATEADD(DAY, -15, @now));
