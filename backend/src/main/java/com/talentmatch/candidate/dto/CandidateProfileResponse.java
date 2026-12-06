package com.talentmatch.candidate.dto;

import java.time.Instant;

import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.candidate.EducationLevel;
import com.talentmatch.user.User;

public record CandidateProfileResponse(Long userId, String firstName, String lastName, String email, String phone,
                                       String headline, String summary, String skills, Integer yearsExperience,
                                       EducationLevel educationLevel, String city, String linkedinUrl,
                                       Instant updatedAt) {

    public static CandidateProfileResponse from(CandidateProfile p) {
        User u = p.getUser();
        return new CandidateProfileResponse(u.getId(), u.getFirstName(), u.getLastName(), u.getEmail(), u.getPhone(),
            p.getHeadline(), p.getSummary(), p.getSkills(), p.getYearsExperience(), p.getEducationLevel(),
            p.getCity(), p.getLinkedinUrl(), p.getUpdatedAt());
    }
}