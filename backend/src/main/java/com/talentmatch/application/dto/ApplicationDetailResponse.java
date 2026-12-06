package com.talentmatch.application.dto;

import java.util.List;
import java.util.Set;

import com.talentmatch.application.ApplicationStatus;
import com.talentmatch.interview.dto.InterviewResponse;

/** allowedTransitions: manual transitions the caller may trigger now (for the UI); the backend re-checks them. */
public record ApplicationDetailResponse(ApplicationSummaryResponse application, String coverLetter,
                                        List<HistoryEntryResponse> history, List<InterviewResponse> interviews,
                                        Set<ApplicationStatus> allowedTransitions, boolean canScheduleInterview) {
}
