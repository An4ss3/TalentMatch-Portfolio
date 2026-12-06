package com.talentmatch.application;

import static com.talentmatch.application.ApplicationStatus.ACCEPTED;
import static com.talentmatch.application.ApplicationStatus.INTERVIEW;
import static com.talentmatch.application.ApplicationStatus.IN_REVIEW;
import static com.talentmatch.application.ApplicationStatus.REJECTED;
import static com.talentmatch.application.ApplicationStatus.SUBMITTED;
import static com.talentmatch.application.ApplicationStatus.WITHDRAWN;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.talentmatch.user.Role;

class ApplicationWorkflowTest {

    @Test
    void recruiterTransitions() {
        assertThat(ApplicationWorkflow.allowedTargets(SUBMITTED, Role.RECRUITER)).containsExactlyInAnyOrder(IN_REVIEW, REJECTED);
        assertThat(ApplicationWorkflow.allowedTargets(IN_REVIEW, Role.RECRUITER)).containsExactly(REJECTED);
        assertThat(ApplicationWorkflow.allowedTargets(INTERVIEW, Role.RECRUITER)).containsExactlyInAnyOrder(ACCEPTED, REJECTED);
    }

    @Test
    void interviewStatusIsNeverAManualTransition() {
        for (ApplicationStatus from : ApplicationStatus.values()) {
            for (Role role : Role.values()) {
                assertThat(ApplicationWorkflow.isAllowed(from, INTERVIEW, role)).isFalse();
            }
        }
    }

    @Test
    void acceptanceOnlyFromInterview() {
        assertThat(ApplicationWorkflow.isAllowed(SUBMITTED, ACCEPTED, Role.RECRUITER)).isFalse();
        assertThat(ApplicationWorkflow.isAllowed(IN_REVIEW, ACCEPTED, Role.RECRUITER)).isFalse();
        assertThat(ApplicationWorkflow.isAllowed(INTERVIEW, ACCEPTED, Role.RECRUITER)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = { "SUBMITTED", "IN_REVIEW", "INTERVIEW" })
    void candidateCanWithdrawAndRecruiterRejectFromEveryActiveStatus(ApplicationStatus from) {
        assertThat(ApplicationWorkflow.allowedTargets(from, Role.CANDIDATE)).containsExactly(WITHDRAWN);
        assertThat(ApplicationWorkflow.isAllowed(from, REJECTED, Role.RECRUITER)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = { "ACCEPTED", "REJECTED", "WITHDRAWN" })
    void terminalStatusesHaveNoTransition(ApplicationStatus from) {
        for (Role role : Role.values()) {
            assertThat(ApplicationWorkflow.allowedTargets(from, role)).isEmpty();
        }
    }

    @ParameterizedTest
    @EnumSource(ApplicationStatus.class)
    void adminHasNoHiringRights(ApplicationStatus from) {
        assertThat(ApplicationWorkflow.allowedTargets(from, Role.ADMIN)).isEmpty();
    }
}
