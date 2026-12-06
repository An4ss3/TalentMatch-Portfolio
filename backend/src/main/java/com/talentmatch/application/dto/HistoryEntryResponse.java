package com.talentmatch.application.dto;

import java.time.Instant;

import com.talentmatch.application.ApplicationStatus;
import com.talentmatch.application.ApplicationStatusHistory;

public record HistoryEntryResponse(ApplicationStatus fromStatus, ApplicationStatus toStatus, String comment,
                                   Long changedById, String changedByName, Instant changedAt) {

    public static HistoryEntryResponse from(ApplicationStatusHistory h) {
        return new HistoryEntryResponse(h.getFromStatus(), h.getToStatus(), h.getComment(),
            h.getChangedBy().getId(), h.getChangedBy().getFullName(), h.getChangedAt());
    }
}
