package com.talentmatch.job.dto;

import java.time.Instant;
import java.time.LocalDate;

import com.talentmatch.job.ContractType;
import com.talentmatch.job.JobOffer;
import com.talentmatch.job.JobStatus;
import com.talentmatch.job.WorkMode;

public record JobOfferResponse(Long id, String reference, String title, String description, String department,
                               String location, ContractType contractType, WorkMode workMode, Integer salaryMin,
                               Integer salaryMax, int positions, LocalDate deadline, JobStatus status,
                               Instant publishedAt, Long recruiterId, String recruiterName,
                               boolean openForApplications, Instant createdAt, Instant updatedAt) {

    public static JobOfferResponse from(JobOffer j, LocalDate today) {
        return new JobOfferResponse(j.getId(), j.getReference(), j.getTitle(), j.getDescription(), j.getDepartment(),
            j.getLocation(), j.getContractType(), j.getWorkMode(), j.getSalaryMin(), j.getSalaryMax(),
            j.getPositions(), j.getDeadline(), j.getStatus(), j.getPublishedAt(), j.getRecruiter().getId(),
            j.getRecruiter().getFullName(), j.isOpenForApplications(today), j.getCreatedAt(), j.getUpdatedAt());
    }
}