-- Removes the records created by the end-to-end browser test (e2e.* accounts, "E2E ..." offers). TalentMatch only.
SET NOCOUNT ON;
SET XACT_ABORT ON;
BEGIN TRANSACTION;
DECLARE @users TABLE (id BIGINT);
DECLARE @jobs TABLE (id BIGINT);
DECLARE @apps TABLE (id BIGINT);
DECLARE @itv TABLE (id BIGINT);
INSERT INTO @users SELECT id FROM users WHERE email LIKE 'e2e.%';
INSERT INTO @jobs SELECT id FROM job_offers WHERE title LIKE 'E2E Spring Developer %';
INSERT INTO @apps SELECT id FROM applications WHERE candidate_id IN (SELECT id FROM @users) OR job_offer_id IN (SELECT id FROM @jobs);
INSERT INTO @itv SELECT id FROM interviews WHERE application_id IN (SELECT id FROM @apps);

DELETE FROM notifications WHERE recipient_id IN (SELECT id FROM @users)
   OR link IN (SELECT '/applications/' + CAST(id AS NVARCHAR(20)) FROM @apps);
DELETE FROM audit_logs WHERE actor_id IN (SELECT id FROM @users)
   OR (entity_type = 'User' AND entity_id IN (SELECT id FROM @users))
   OR (entity_type = 'JobOffer' AND entity_id IN (SELECT id FROM @jobs))
   OR (entity_type = 'Interview' AND entity_id IN (SELECT id FROM @itv));
DELETE FROM interviews WHERE id IN (SELECT id FROM @itv);
DELETE FROM application_status_history WHERE application_id IN (SELECT id FROM @apps);
DELETE FROM applications WHERE id IN (SELECT id FROM @apps);
DELETE FROM job_offers WHERE id IN (SELECT id FROM @jobs);
DELETE FROM candidate_profiles WHERE user_id IN (SELECT id FROM @users);
DELETE FROM users WHERE id IN (SELECT id FROM @users);
COMMIT;
SELECT (SELECT COUNT(*) FROM users), (SELECT COUNT(*) FROM job_offers), (SELECT COUNT(*) FROM applications),
       (SELECT COUNT(*) FROM interviews), (SELECT COUNT(*) FROM application_status_history),
       (SELECT COUNT(*) FROM notifications), (SELECT COUNT(*) FROM audit_logs);
