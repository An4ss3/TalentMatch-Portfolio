package com.talentmatch.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT settings. The secret is a Base64-encoded HMAC-SHA256 key (at least 256 bits)
 * supplied through TALENTMATCH_JWT_SECRET or the git-ignored application-local.yml.
 */
@ConfigurationProperties(prefix = "talentmatch.jwt")
public record JwtProperties(String secret, Duration expiration) {
}
