-- TalentMatch: drop and recreate ONLY the TalentMatch database (demo reset).
-- Run:  sqlcmd -S localhost -E -C -i database\reset-database.sql
-- Then start the backend: Flyway recreates the schema and demo data.

IF DB_ID(N'TalentMatch') IS NOT NULL
BEGIN
    ALTER DATABASE [TalentMatch] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
    DROP DATABASE [TalentMatch];
    PRINT 'Database TalentMatch dropped.';
END
GO

CREATE DATABASE [TalentMatch];
PRINT 'Database TalentMatch created.';
GO
