package com.talentmatch.user.dto;

import java.time.Instant;

import com.talentmatch.user.Role;
import com.talentmatch.user.User;

/** Public view of an account. Never contains the password hash. */
public record UserResponse(Long id, String email, String firstName, String lastName, String phone,
                           Role role, boolean active, Instant createdAt) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getFirstName(), u.getLastName(), u.getPhone(),
            u.getRole(), u.isActive(), u.getCreatedAt());
    }
}