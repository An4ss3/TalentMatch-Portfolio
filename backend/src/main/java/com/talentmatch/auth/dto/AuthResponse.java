package com.talentmatch.auth.dto;

import java.time.Instant;

import com.talentmatch.user.dto.UserResponse;

public record AuthResponse(String accessToken, String tokenType, Instant expiresAt, UserResponse user) {
}