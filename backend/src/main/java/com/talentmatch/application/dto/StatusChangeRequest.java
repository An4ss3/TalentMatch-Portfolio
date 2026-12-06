package com.talentmatch.application.dto;

import com.talentmatch.application.ApplicationStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A comment is required when rejecting. */
public record StatusChangeRequest(@NotNull ApplicationStatus status, @Size(max = 1000) String comment) {
}
