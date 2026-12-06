package com.talentmatch.interview.dto;

import java.time.Instant;

import com.talentmatch.interview.InterviewType;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Schedule or reschedule. scheduledAt is an ISO-8601 instant, e.g. 2026-12-10T09:00:00Z. */
public record InterviewRequest(
    @NotNull Instant scheduledAt,
    @NotNull @Min(15) @Max(240) Integer durationMinutes,
    @NotNull InterviewType type,
    @Size(max = 255) String locationOrLink) {
}
