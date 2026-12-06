package com.talentmatch.job.dto;

import java.time.LocalDate;

import com.talentmatch.job.ContractType;
import com.talentmatch.job.WorkMode;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record JobOfferRequest(
    @NotBlank @Size(max = 150) String title,
    @NotBlank @Size(max = 4000) String description,
    @Size(max = 80) String department,
    @NotBlank @Size(max = 80) String location,
    @NotNull ContractType contractType,
    @NotNull WorkMode workMode,
    @PositiveOrZero Integer salaryMin,
    @PositiveOrZero Integer salaryMax,
    @NotNull @Min(1) @Max(100) Integer positions,
    LocalDate deadline) {

    @AssertTrue(message = "salaryMin must be less than or equal to salaryMax")
    public boolean isSalaryRangeValid() {
        return salaryMin == null || salaryMax == null || salaryMin <= salaryMax;
    }
}