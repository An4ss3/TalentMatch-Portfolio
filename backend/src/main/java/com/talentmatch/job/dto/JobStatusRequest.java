package com.talentmatch.job.dto;

import com.talentmatch.job.JobStatus;

import jakarta.validation.constraints.NotNull;

public record JobStatusRequest(@NotNull JobStatus status) {
}