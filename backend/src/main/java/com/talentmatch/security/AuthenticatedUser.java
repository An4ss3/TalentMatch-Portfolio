package com.talentmatch.security;

import com.talentmatch.user.Role;

/** Principal of an authenticated request, rebuilt from the database on every request. */
public record AuthenticatedUser(Long id, String email, Role role) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public boolean isRecruiter() {
        return role == Role.RECRUITER;
    }

    public boolean isCandidate() {
        return role == Role.CANDIDATE;
    }
}