package com.talentmatch.interview.dto;

import java.time.Instant;

import com.talentmatch.application.Application;
import com.talentmatch.interview.Interview;
import com.talentmatch.interview.InterviewStatus;
import com.talentmatch.interview.InterviewType;

/** rating and feedback are internal: null for candidates. */
public record InterviewResponse(Long id, Long applicationId, Long jobOfferId, String jobReference, String jobTitle,
                                Long candidateId, String candidateName, Long interviewerId, String interviewerName,
                                Instant scheduledAt, int durationMinutes, InterviewType type, String locationOrLink,
                                InterviewStatus status, Integer rating, String feedback) {

    public static InterviewResponse from(Interview i, boolean includeEvaluation) {
        return from(i, i.getApplication(), includeEvaluation);
    }

    public static InterviewResponse from(Interview i, Application a, boolean includeEvaluation) {
        var job = a.getJobOffer();
        return new InterviewResponse(i.getId(), a.getId(), job.getId(), job.getReference(), job.getTitle(),
            a.getCandidate().getId(), a.getCandidate().getFullName(), i.getInterviewer().getId(),
            i.getInterviewer().getFullName(), i.getScheduledAt(), i.getDurationMinutes(), i.getType(),
            i.getLocationOrLink(), i.getStatus(), includeEvaluation ? i.getRating() : null,
            includeEvaluation ? i.getFeedback() : null);
    }
}
