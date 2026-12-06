package com.talentmatch.application.dto;

import java.time.Instant;

import com.talentmatch.application.Application;
import com.talentmatch.application.ApplicationStatus;
import com.talentmatch.job.JobStatus;

public record ApplicationSummaryResponse(Long id, ApplicationStatus status, Instant submittedAt, Instant updatedAt,
                                         Long candidateId, String candidateName, String candidateEmail,
                                         Long jobOfferId, String jobReference, String jobTitle, JobStatus jobStatus,
                                         Long recruiterId, String recruiterName) {

    public static ApplicationSummaryResponse from(Application a) {
        var c = a.getCandidate();
        var j = a.getJobOffer();
        return new ApplicationSummaryResponse(a.getId(), a.getStatus(), a.getSubmittedAt(), a.getUpdatedAt(),
            c.getId(), c.getFullName(), c.getEmail(), j.getId(), j.getReference(), j.getTitle(), j.getStatus(),
            j.getRecruiter().getId(), j.getRecruiter().getFullName());
    }
}
