package com.talentmatch;

/** Shared test settings (same throwaway key as application-test.yml, not a real secret). */
public final class TestProperties {

    public static final String JWT_SECRET =
        "talentmatch.jwt.secret=dGVzdC1vbmx5LWtleS1ub3QtYS1yZWFsLXNlY3JldC0xMjM0NTY3OA==";

    private TestProperties() {
    }
}