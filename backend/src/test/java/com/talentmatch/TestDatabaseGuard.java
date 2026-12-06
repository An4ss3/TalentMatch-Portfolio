package com.talentmatch;

import javax.sql.DataSource;

import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Test-only safeguard (src/test, never packaged). Before Flyway touches the database, checks that the
 * connection really targets TalentMatch_Test, then rebuilds it: clean + migrate (V1 schema, V2 demo data).
 * Every test context therefore starts from the same deterministic data, and a misconfigured test run
 * (missing "test" profile, wrong URL) fails before any read or write on another database.
 */
@Configuration(proxyBeanMethods = false)
public class TestDatabaseGuard {

    public static final String TEST_DATABASE = "TalentMatch_Test";

    @Bean
    FlywayMigrationStrategy cleanAndMigrateTestDatabase() {
        return flyway -> {
            assertTestDatabase(flyway.getConfiguration().getDataSource());
            flyway.clean();
            flyway.migrate();
        };
    }

    public static void assertTestDatabase(DataSource dataSource) {
        assertTestDatabase(new JdbcTemplate(dataSource));
    }

    public static void assertTestDatabase(JdbcTemplate jdbc) {
        String current = jdbc.queryForObject("SELECT DB_NAME()", String.class);
        if (!TEST_DATABASE.equals(current)) {
            throw new IllegalStateException("Refusing to run tests against database '" + current
                + "'. Tests must use " + TEST_DATABASE + " (activate the \"test\" profile; see README).");
        }
    }
}
