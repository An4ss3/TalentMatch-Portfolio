package com.talentmatch.dashboard;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.talentmatch.ApiTestSupport;

/** Expected values are computed with SQL on the same data, so the test does not depend on the seed date. */
class DashboardApiTest extends ApiTestSupport {

    private static String kpi(String key) {
        return "$.indicators[?(@.key == '" + key + "')].value";
    }

    private int sql(String query, Object... args) {
        return jdbc.queryForObject(query, Integer.class, args);
    }

    @Test
    void adminDashboardCoversThePlatform() throws Exception {
        int upcoming = sql("SELECT COUNT(*) FROM interviews WHERE status = 'SCHEDULED' AND scheduled_at > SYSUTCDATETIME()");
        getAs(ADMIN, "/api/dashboard")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("ADMIN"))
            .andExpect(jsonPath(kpi("activeUsers"), contains(13)))
            .andExpect(jsonPath(kpi("publishedOffers"), contains(7)))
            .andExpect(jsonPath(kpi("totalApplications"), contains(40)))
            .andExpect(jsonPath(kpi("acceptedApplications"), contains(5)))
            .andExpect(jsonPath(kpi("upcomingInterviews"), contains(upcoming)))
            .andExpect(jsonPath("$.charts[?(@.key == 'applicationsByStatus')].points[?(@.label == 'SUBMITTED')].value",
                contains(sql("SELECT COUNT(*) FROM applications WHERE status = 'SUBMITTED'"))))
            .andExpect(jsonPath("$.charts[?(@.key == 'applicationsPerMonth')].points.length()", contains(6)))
            .andExpect(jsonPath("$.charts[?(@.key == 'activeUsersByRole')].points[?(@.label == 'CANDIDATE')].value",
                contains(9)));
    }

    @Test
    void recruiterDashboardIsLimitedToOwnOffers() throws Exception {
        long sara = userId(SARA);
        getAs(SARA, "/api/dashboard")
            .andExpect(jsonPath("$.role").value("RECRUITER"))
            .andExpect(jsonPath(kpi("activeOffers"), contains(3)))
            .andExpect(jsonPath(kpi("receivedApplications"), contains(18)))
            .andExpect(jsonPath(kpi("pendingReview"), contains(sql(
                "SELECT COUNT(*) FROM applications a JOIN job_offers j ON j.id = a.job_offer_id "
                    + "WHERE j.recruiter_id = ? AND a.status = 'SUBMITTED'", sara))))
            .andExpect(jsonPath(kpi("upcomingInterviews"), contains(sql(
                "SELECT COUNT(*) FROM interviews i JOIN applications a ON a.id = i.application_id "
                    + "JOIN job_offers j ON j.id = a.job_offer_id WHERE j.recruiter_id = ? AND i.status = 'SCHEDULED' "
                    + "AND i.scheduled_at > SYSUTCDATETIME()", sara))))
            .andExpect(jsonPath("$.charts.length()").value(2));
    }

    @Test
    void candidateDashboardReflectsNewData() throws Exception {
        getAs(OMAR, "/api/dashboard")
            .andExpect(jsonPath("$.role").value("CANDIDATE"))
            .andExpect(jsonPath(kpi("submittedApplications"), contains(4)))
            .andExpect(jsonPath(kpi("inProgress"), contains(3)))
            .andExpect(jsonPath(kpi("acceptedApplications"), contains(0)));

        postAs(OMAR, "{\"jobOfferId\":2}", "/api/applications").andExpect(status().isCreated());

        getAs(OMAR, "/api/dashboard")
            .andExpect(jsonPath(kpi("submittedApplications"), contains(5)))
            .andExpect(jsonPath(kpi("inProgress"), contains(4)))
            .andExpect(jsonPath("$.charts[0].points[?(@.label == 'SUBMITTED')].value", contains(2)));
    }

    @Test
    void dashboardRequiresAuthentication() throws Exception {
        getAs(null, "/api/dashboard").andExpect(status().isUnauthorized());
    }
}
