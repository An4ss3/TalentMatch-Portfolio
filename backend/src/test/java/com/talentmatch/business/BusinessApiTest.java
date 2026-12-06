package com.talentmatch.business;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;

import com.talentmatch.ApiTestSupport;

/**
 * Business rules at API level on the demo seed (rolled back after each test).
 * Seed facts used: job 1 (Sara, 2 positions, 1 accepted), job 3 (Sara, deadline passed), job 4 (Karim, CLOSED),
 * job 11 (Karim, DRAFT); application 12 (Omar, job 1, INTERVIEW, interview 10 COMPLETED + 11 SCHEDULED).
 */
class BusinessApiTest extends ApiTestSupport {

    private static final String SLOT = "{\"scheduledAt\":\"%s\",\"durationMinutes\":60,\"type\":\"VIDEO\",\"locationOrLink\":\"https://meet.example/x\"}";

    @org.springframework.beans.factory.annotation.Autowired jakarta.persistence.EntityManager em;

    private Instant scheduledAtOf(long interviewId) {
        return jdbc.queryForObject("SELECT scheduled_at FROM interviews WHERE id = ?", Timestamp.class, interviewId)
            .toLocalDateTime().toInstant(java.time.ZoneOffset.UTC);
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    private static String freeSlot(int days) {
        return String.format(SLOT, Instant.now().plus(days, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS));
    }

    // ---------------------------------------------------------------- job offers

    @Test
    void jobSearchIsScopedFilteredSortedAndPaginated() throws Exception {
        getAs(YASSINE, "/api/jobs?size=50").andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(7));
        getAs(SARA, "/api/jobs").andExpect(jsonPath("$.totalElements").value(4));
        getAs(ADMIN, "/api/jobs").andExpect(jsonPath("$.totalElements").value(12));
        getAs(YASSINE, "/api/jobs?q=java").andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].reference").value("JOB-2026-0001"));
        getAs(YASSINE, "/api/jobs?contractType=CDI&sort=title,asc&size=2")
            .andExpect(jsonPath("$.totalElements").value(4))
            .andExpect(jsonPath("$.totalPages").value(2))
            .andExpect(jsonPath("$.content[0].title").value("Angular Front-End Developer"));
        getAs(YASSINE, "/api/jobs?q=zzz-nothing").andExpect(jsonPath("$.totalElements").value(0));
        getAs(YASSINE, "/api/jobs?sort=recruiter.passwordHash").andExpect(status().isBadRequest());
    }

    @Test
    void draftOffersAreVisibleToTheirOwnerOnly() throws Exception {
        getAs(YASSINE, "/api/jobs/11").andExpect(status().isNotFound());
        getAs(SARA, "/api/jobs/11").andExpect(status().isNotFound());
        getAs(KARIM, "/api/jobs/11").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DRAFT"));
        getAs(YASSINE, "/api/jobs/4").andExpect(status().isOk()); // closed, but Yassine applied to it
        getAs(OMAR, "/api/jobs/10").andExpect(status().isNotFound()); // closed, never applied
    }

    @Test
    void recruiterJobLifecycleAndGuards() throws Exception {
        String body = "{\"title\":\"Backend Intern\",\"description\":\"Spring internship\",\"location\":\"Rabat\","
            + "\"contractType\":\"INTERNSHIP\",\"workMode\":\"ONSITE\",\"salaryMin\":3000,\"salaryMax\":4000,\"positions\":1}";
        String created = postAs(SARA, body, "/api/jobs")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andExpect(jsonPath("$.reference", startsWith("JOB-")))
            .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(created.replaceAll("^\\{\"id\":(\\d+).*", "$1"));

        postAs(YASSINE, body, "/api/jobs").andExpect(status().isForbidden());
        putAs(KARIM, body, "/api/jobs/{id}", id).andExpect(status().isNotFound());
        putAs(SARA, body.replace("\"positions\":1", "\"positions\":2"), "/api/jobs/{id}", id)
            .andExpect(status().isOk()).andExpect(jsonPath("$.positions").value(2));
        patchAs(SARA, "{\"status\":\"CLOSED\"}", "/api/jobs/{id}/status", id).andExpect(status().isConflict());
        patchAs(SARA, "{\"status\":\"PUBLISHED\"}", "/api/jobs/{id}/status", id)
            .andExpect(status().isOk()).andExpect(jsonPath("$.openForApplications").value(true));

        postAs(YASSINE, "{\"jobOfferId\":" + id + "}", "/api/applications").andExpect(status().isCreated());
        deleteAs(SARA, "/api/jobs/{id}", id).andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail", containsString("Close it instead")));
        patchAs(SARA, "{\"status\":\"CLOSED\"}", "/api/jobs/{id}/status", id).andExpect(status().isOk());
        putAs(SARA, body, "/api/jobs/{id}", id).andExpect(status().isConflict());
        postAs(ADAM, "{\"jobOfferId\":" + id + "}", "/api/applications").andExpect(status().isConflict());

        assertThat(count("SELECT COUNT(*) FROM audit_logs WHERE entity_type = 'JobOffer' AND entity_id = ?", id))
            .isEqualTo(4); // created, updated, published, closed
    }

    @Test
    void draftWithoutApplicationsCanBeDeletedAndAdminCanCloseAnyOffer() throws Exception {
        deleteAs(KARIM, "/api/jobs/11").andExpect(status().isNoContent());
        getAs(KARIM, "/api/jobs/11").andExpect(status().isNotFound());
        patchAs(ADMIN, "{\"status\":\"CLOSED\"}", "/api/jobs/5/status").andExpect(status().isOk());
        patchAs(ADMIN, "{\"status\":\"PUBLISHED\"}", "/api/jobs/12/status").andExpect(status().isConflict());
    }

    @Test
    void jobValidationErrors() throws Exception {
        postAs(SARA, "{\"title\":\"\",\"description\":\"d\",\"location\":\"Rabat\",\"contractType\":\"CDI\",\"workMode\":\"REMOTE\","
                + "\"salaryMin\":5000,\"salaryMax\":1000,\"positions\":0}", "/api/jobs")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.title").exists())
            .andExpect(jsonPath("$.fieldErrors.positions").exists())
            .andExpect(jsonPath("$.fieldErrors.salaryRangeValid").exists());
        postAs(SARA, "{\"title\":\"T\",\"description\":\"d\",\"location\":\"Rabat\",\"contractType\":\"NOPE\","
                + "\"workMode\":\"REMOTE\",\"positions\":1}", "/api/jobs")
            .andExpect(status().isBadRequest());
    }

    // ---------------------------------------------------------------- applications

    @Test
    void applicationRules() throws Exception {
        postAs(YASSINE, "{\"jobOfferId\":3}", "/api/applications").andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail", containsString("deadline")));
        postAs(YASSINE, "{\"jobOfferId\":4}", "/api/applications").andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail", containsString("closed")));
        postAs(YASSINE, "{\"jobOfferId\":11}", "/api/applications").andExpect(status().isNotFound());
        postAs(ADMIN, "{\"jobOfferId\":1}", "/api/applications").andExpect(status().isForbidden());
        postAs(SARA, "{\"jobOfferId\":1}", "/api/applications").andExpect(status().isForbidden());

        int saraUnread = count("SELECT COUNT(*) FROM notifications WHERE recipient_id = ? AND is_read = 0", userId(SARA));
        postAs(YASSINE, "{\"jobOfferId\":1,\"coverLetter\":\"Hello\"}", "/api/applications")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.application.status").value("SUBMITTED"))
            .andExpect(jsonPath("$.history.length()").value(1))
            .andExpect(jsonPath("$.allowedTransitions[0]").value("WITHDRAWN"));
        postAs(YASSINE, "{\"jobOfferId\":1}", "/api/applications").andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value("You have already applied to this job offer"));
        assertThat(count("SELECT COUNT(*) FROM notifications WHERE recipient_id = ? AND is_read = 0", userId(SARA)))
            .isEqualTo(saraUnread + 1);
    }

    @Test
    void completeWorkflowFromSubmissionToAcceptance() throws Exception {
        String detail = postAs(YASSINE, "{\"jobOfferId\":1}", "/api/applications")
            .andReturn().getResponse().getContentAsString();
        long appId = Long.parseLong(detail.replaceAll("^\\{\"application\":\\{\"id\":(\\d+).*", "$1"));

        patchAs(SARA, "{\"status\":\"IN_REVIEW\"}", "/api/applications/{id}/status", appId)
            .andExpect(status().isOk()).andExpect(jsonPath("$.canScheduleInterview").value(true));
        patchAs(SARA, "{\"status\":\"INTERVIEW\"}", "/api/applications/{id}/status", appId)
            .andExpect(status().isConflict()).andExpect(jsonPath("$.detail", containsString("Schedule an interview")));

        String interview = postAs(SARA, freeSlot(20), "/api/applications/{id}/interviews", appId)
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long interviewId = Long.parseLong(interview.replaceAll("^\\{\"id\":(\\d+).*", "$1"));
        getAs(YASSINE, "/api/applications/{id}", appId).andExpect(jsonPath("$.application.status").value("INTERVIEW"));

        patchAs(SARA, "{\"status\":\"ACCEPTED\"}", "/api/applications/{id}/status", appId)
            .andExpect(status().isConflict()).andExpect(jsonPath("$.detail", containsString("completed interview")));
        patchAs(SARA, "{\"rating\":4,\"feedback\":\"Good\"}", "/api/interviews/{id}/complete", interviewId)
            .andExpect(status().isConflict()); // still in the future

        jdbc.update("UPDATE interviews SET scheduled_at = DATEADD(HOUR, -1, SYSUTCDATETIME()) WHERE id = ?", interviewId);
        em.clear(); // the JDBC update bypasses the shared persistence context of the test transaction
        patchAs(SARA, "{\"rating\":6,\"feedback\":\"Good\"}", "/api/interviews/{id}/complete", interviewId)
            .andExpect(status().isBadRequest());
        patchAs(SARA, "{\"rating\":5,\"feedback\":\"Strong profile\"}", "/api/interviews/{id}/complete", interviewId)
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        patchAs(SARA, "{\"status\":\"ACCEPTED\",\"comment\":\"Welcome\"}", "/api/applications/{id}/status", appId)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.application.status").value("ACCEPTED"))
            .andExpect(jsonPath("$.allowedTransitions.length()").value(0));

        assertThat(jdbc.queryForList("SELECT to_status FROM application_status_history WHERE application_id = ? "
            + "ORDER BY changed_at, id", String.class, appId))
            .containsExactly("SUBMITTED", "IN_REVIEW", "INTERVIEW", "ACCEPTED");
        assertThat(count("SELECT COUNT(*) FROM notifications WHERE recipient_id = ? AND link = ?",
            userId(YASSINE), "/applications/" + appId)).isEqualTo(3); // in review, interview scheduled, accepted
        assertThat(count("SELECT COUNT(*) FROM audit_logs WHERE entity_type = 'Application'")).isZero();

        // Job 1 now has 2 accepted for 2 positions: the next acceptance is refused.
        patchAs(SARA, "{\"status\":\"ACCEPTED\"}", "/api/applications/12/status").andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail", containsString("already filled")));
    }

    @Test
    void existingApplicationsStayProcessableAfterDeadlineAndInterviewsCannotOverlap() throws Exception {
        Instant busy = scheduledAtOf(11); // Sara, 90 min
        String overlapping = String.format(SLOT, busy.plus(30, ChronoUnit.MINUTES));
        // Application 23: job 3 whose deadline has passed, IN_REVIEW
        postAs(SARA, overlapping, "/api/applications/23/interviews").andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail", containsString("You already have")));
        postAs(SARA, String.format(SLOT, busy.plus(3, ChronoUnit.HOURS)), "/api/applications/23/interviews")
            .andExpect(status().isCreated());
        getAs(SARA, "/api/applications/23").andExpect(jsonPath("$.application.status").value("INTERVIEW"));

        // Candidate overlap: Omar already has interview 15 (Sara); Lina tries the same slot for application 36.
        patchAs(LINA, "{\"status\":\"IN_REVIEW\"}", "/api/applications/36/status").andExpect(status().isOk());
        postAs(LINA, String.format(SLOT, scheduledAtOf(15).plus(15, ChronoUnit.MINUTES)), "/api/applications/36/interviews")
            .andExpect(status().isConflict()).andExpect(jsonPath("$.detail", containsString("The candidate already has")));

        postAs(SARA, String.format(SLOT, Instant.now().minus(1, ChronoUnit.HOURS)), "/api/applications/23/interviews")
            .andExpect(status().isBadRequest());
        postAs(SARA, freeSlot(30), "/api/applications/15/interviews").andExpect(status().isConflict()); // SUBMITTED
    }

    @Test
    void rescheduleAndCancelInterview() throws Exception {
        putAs(SARA, freeSlot(25), "/api/interviews/11").andExpect(status().isOk());
        patchAs(KARIM, "", "/api/interviews/11/cancel").andExpect(status().isNotFound());
        patchAs(SARA, "", "/api/interviews/11/cancel").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        patchAs(SARA, "", "/api/interviews/11/cancel").andExpect(status().isConflict());
        assertThat(count("SELECT COUNT(*) FROM notifications WHERE recipient_id = ? AND type IN "
            + "('INTERVIEW_RESCHEDULED','INTERVIEW_CANCELLED') AND link = '/applications/12'", userId(OMAR))).isEqualTo(2);
    }

    @Test
    void withdrawalFromInterviewCancelsScheduledInterviews() throws Exception {
        patchAs(OMAR, "{\"status\":\"WITHDRAWN\",\"comment\":\"Accepted another offer\"}", "/api/applications/12/status")
            .andExpect(status().isOk()).andExpect(jsonPath("$.application.status").value("WITHDRAWN"));
        assertThat(jdbc.queryForObject("SELECT status FROM interviews WHERE id = 11", String.class)).isEqualTo("CANCELLED");
        assertThat(jdbc.queryForObject("SELECT status FROM interviews WHERE id = 10", String.class)).isEqualTo("COMPLETED");
        patchAs(OMAR, "{\"status\":\"WITHDRAWN\"}", "/api/applications/12/status").andExpect(status().isConflict());
        patchAs(OMAR, "{\"status\":\"ACCEPTED\"}", "/api/applications/22/status").andExpect(status().isConflict());
    }

    @Test
    void rejectionRequiresCommentAndIsFinal() throws Exception {
        patchAs(SARA, "{\"status\":\"REJECTED\"}", "/api/applications/15/status").andExpect(status().isBadRequest());
        patchAs(SARA, "{\"status\":\"REJECTED\",\"comment\":\"Profile too junior\"}", "/api/applications/15/status")
            .andExpect(status().isOk());
        patchAs(SARA, "{\"status\":\"IN_REVIEW\"}", "/api/applications/15/status").andExpect(status().isConflict());
        patchAs(SARA, "{\"status\":\"BOGUS\"}", "/api/applications/16/status").andExpect(status().isBadRequest());
    }

    @Test
    void ownershipIsEnforcedOnApplications() throws Exception {
        getAs(KARIM, "/api/applications/12").andExpect(status().isNotFound());
        patchAs(KARIM, "{\"status\":\"IN_REVIEW\"}", "/api/applications/15/status").andExpect(status().isNotFound());
        getAs(OMAR, "/api/applications/13").andExpect(status().isNotFound());
        patchAs(OMAR, "{\"status\":\"WITHDRAWN\"}", "/api/applications/13/status").andExpect(status().isNotFound());
        postAs(KARIM, freeSlot(30), "/api/applications/23/interviews").andExpect(status().isNotFound());
        getAs(ADMIN, "/api/applications/12").andExpect(status().isOk())
            .andExpect(jsonPath("$.allowedTransitions.length()").value(0));
        patchAs(ADMIN, "{\"status\":\"REJECTED\",\"comment\":\"x\"}", "/api/applications/12/status")
            .andExpect(status().isForbidden());
        postAs(ADMIN, freeSlot(30), "/api/applications/23/interviews").andExpect(status().isForbidden());
        getAs(OMAR, "/api/applications").andExpect(jsonPath("$.totalElements").value(4)); // applications 3, 12, 22, 36
        getAs(ADMIN, "/api/applications").andExpect(jsonPath("$.totalElements").value(40));
    }

    @Test
    void applicationSearchFiltersAndSorting() throws Exception {
        getAs(SARA, "/api/applications?q=omar").andExpect(jsonPath("$.totalElements").value(2));
        getAs(SARA, "/api/applications?status=INTERVIEW&sort=candidateName,asc")
            .andExpect(jsonPath("$.totalElements").value(4))
            .andExpect(jsonPath("$.content[0].candidateName").value("Yassine Amrani"));
        getAs(SARA, "/api/applications?jobId=1").andExpect(jsonPath("$.totalElements").value(7));
        getAs(SARA, "/api/applications?jobId=4").andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void interviewEvaluationIsHiddenFromCandidates() throws Exception {
        getAs(OMAR, "/api/applications/12").andExpect(jsonPath("$.interviews[0].rating").doesNotExist());
        getAs(SARA, "/api/applications/12").andExpect(jsonPath("$.interviews[0].rating").value(4));
        getAs(OMAR, "/api/interviews?status=SCHEDULED").andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.content[0].feedback").doesNotExist());
        getAs(SARA, "/api/interviews?status=SCHEDULED").andExpect(jsonPath("$.totalElements").value(3));
    }

    // ---------------------------------------------------------------- notifications and audit

    @Test
    void notificationsArePrivateToTheirRecipient() throws Exception {
        getAs(SARA, "/api/notifications/unread-count").andExpect(jsonPath("$.count").value(2));
        Long id = jdbc.queryForObject("SELECT TOP 1 id FROM notifications WHERE recipient_id = ? AND is_read = 0",
            Long.class, userId(SARA));
        patchAs(KARIM, "", "/api/notifications/{id}/read", id).andExpect(status().isNotFound());
        deleteAs(KARIM, "/api/notifications/{id}", id).andExpect(status().isNotFound());
        patchAs(SARA, "", "/api/notifications/{id}/read", id).andExpect(status().isOk()).andExpect(jsonPath("$.read").value(true));
        getAs(SARA, "/api/notifications?unreadOnly=true").andExpect(jsonPath("$.totalElements").value(1));
        patchAs(SARA, "", "/api/notifications/read-all").andExpect(jsonPath("$.updated").value(1));
        getAs(SARA, "/api/notifications/unread-count").andExpect(jsonPath("$.count").value(0));
        deleteAs(SARA, "/api/notifications/{id}", id).andExpect(status().isNoContent());
    }

    @Test
    void adminSearchesAuditLog() throws Exception {
        getAs(ADMIN, "/api/audit-logs?action=JOB_CLOSED").andExpect(jsonPath("$.totalElements").value(3));
        getAs(ADMIN, "/api/audit-logs?entityType=User&sort=createdAt,asc")
            .andExpect(jsonPath("$.content[0].actorName").value("Amina El Idrissi"));
    }
}
