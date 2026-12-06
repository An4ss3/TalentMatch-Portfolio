-- TalentMatch: create the dedicated TEST database (Windows authentication).
-- Run:  sqlcmd -S localhost -E -C -i database\create-test-database.sql
-- The backend tests (Spring profile "test") rebuild its schema and demo data with Flyway
-- at every run. Never point the tests at the main TalentMatch database.

IF DB_ID(N'TalentMatch_Test') IS NULL
BEGIN
    CREATE DATABASE [TalentMatch_Test];
    PRINT 'Database TalentMatch_Test created.';
END
ELSE
    PRINT 'Database TalentMatch_Test already exists.';
GO
