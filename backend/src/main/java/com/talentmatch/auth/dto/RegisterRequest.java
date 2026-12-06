package com.talentmatch.auth.dto;

import com.talentmatch.user.dto.ValidationRules;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Public self-registration, always as CANDIDATE. */
public record RegisterRequest(
    @NotBlank @Email @Size(max = 150) String email,
    @NotBlank @Pattern(regexp = ValidationRules.PASSWORD_REGEX, message = ValidationRules.PASSWORD_MESSAGE) String password,
    @NotBlank @Size(max = 60) String firstName,
    @NotBlank @Size(max = 60) String lastName,
    @Pattern(regexp = ValidationRules.PHONE_REGEX, message = "Invalid phone number") String phone) {
}