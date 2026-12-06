package com.talentmatch;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = TestProperties.JWT_SECRET)
@ActiveProfiles("test")
class TalentMatchApplicationTests {

    @Test
    void contextLoads() {
        // Starts the full context: Flyway migrations and Hibernate schema validation must succeed.
    }
}