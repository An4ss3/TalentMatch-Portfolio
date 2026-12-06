package com.talentmatch.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Admin update. The role is fixed at creation because offers and applications depend on it. */
public record UpdateUserRequest(
    @NotBlank @Email @Size(max = 150) String email,
    @NotBlank @Size(max = 60) String firstName,
    @NotBlank @Size(max = 60) String lastName,
    @Pattern(regexp = ValidationRules.PHONE_REGEX, message = "Invalid phone number") String phone) {
}