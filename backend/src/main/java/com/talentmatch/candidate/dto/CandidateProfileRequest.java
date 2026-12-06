package com.talentmatch.candidate.dto;

import com.talentmatch.candidate.EducationLevel;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CandidateProfileRequest(
    @Size(max = 150) String headline,
    @Size(max = 2000) String summary,
    @Size(max = 500) String skills,
    @Min(0) @Max(60) Integer yearsExperience,
    EducationLevel educationLevel,
    @Size(max = 80) String city,
    @Size(max = 255) @Pattern(regexp = "^(https?://.+)?$", message = "Must be an http(s) URL") String linkedinUrl) {
}