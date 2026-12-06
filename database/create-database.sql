-- TalentMatch: create the dedicated database (Windows authentication).
-- Run:  sqlcmd -S localhost -E -C -i database\create-database.sql
-- Tables and demo data are created by Flyway at backend startup
-- (backend/src/main/resources/db/migration). Touches no other database.

IF DB_ID(N'TalentMatch') IS NULL
BEGIN
    CREATE DATABASE [TalentMatch];
    PRINT 'Database TalentMatch created.';
END
ELSE
    PRINT 'Database TalentMatch already exists.';
GO
