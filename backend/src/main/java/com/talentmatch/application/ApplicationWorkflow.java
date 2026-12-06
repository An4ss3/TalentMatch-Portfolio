package com.talentmatch.application;

import static com.talentmatch.application.ApplicationStatus.ACCEPTED;
import static com.talentmatch.application.ApplicationStatus.INTERVIEW;
import static com.talentmatch.application.ApplicationStatus.IN_REVIEW;
import static com.talentmatch.application.ApplicationStatus.REJECTED;
import static com.talentmatch.application.ApplicationStatus.SUBMITTED;
import static com.talentmatch.application.ApplicationStatus.WITHDRAWN;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import com.talentmatch.user.Role;

/**
 * Manual transitions allowed per role (ARCHITECTURE §5.2).
 * IN_REVIEW -> INTERVIEW is not manual: it happens when the first interview is scheduled.
 * ADMIN supervises and has no transition.
 */
public final class ApplicationWorkflow {

    private static final Set<ApplicationStatus> ACTIVE = EnumSet.of(SUBMITTED, IN_REVIEW, INTERVIEW);

    private static final Map<ApplicationStatus, Set<ApplicationStatus>> RECRUITER = Map.of(
        SUBMITTED, EnumSet.of(IN_REVIEW, REJECTED),
        IN_REVIEW, EnumSet.of(REJECTED),
        INTERVIEW, EnumSet.of(ACCEPTED, REJECTED));

    private ApplicationWorkflow() {
    }

    public static Set<ApplicationStatus> allowedTargets(ApplicationStatus from, Role role) {
        if (!isActive(from)) {
            return Set.of();
        }
        return switch (role) {
            case RECRUITER -> RECRUITER.getOrDefault(from, Set.of());
            case CANDIDATE -> EnumSet.of(WITHDRAWN);
            case ADMIN -> Set.of();
        };
    }

    public static boolean isAllowed(ApplicationStatus from, ApplicationStatus to, Role role) {
        return allowedTargets(from, role).contains(to);
    }

    /** Non-terminal statuses: the application can still be processed. */
    public static boolean isActive(ApplicationStatus status) {
        return ACTIVE.contains(status);
    }
}
