package com.talentmatch.dashboard;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.talentmatch.application.ApplicationStatus;
import com.talentmatch.dashboard.DashboardResponse.Chart;
import com.talentmatch.dashboard.DashboardResponse.Indicator;
import com.talentmatch.dashboard.DashboardResponse.Point;
import com.talentmatch.security.AuthenticatedUser;
import com.talentmatch.user.Role;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

/**
 * Aggregate JPQL queries only; nothing is hard-coded. Every query is restricted to the caller's
 * scope: admin = whole platform, recruiter = own offers, candidate = own applications.
 */
@Service
public class DashboardService {

    private static final int MONTHS = 6;

    private final EntityManager em;
    private final Clock clock;

    public DashboardService(EntityManager em, Clock clock) {
        this.em = em;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DashboardResponse dashboard(AuthenticatedUser me) {
        return switch (me.role()) {
            case ADMIN -> admin();
            case RECRUITER -> recruiter(me.id());
            case CANDIDATE -> candidate(me.id());
        };
    }

    private DashboardResponse admin() {
        Scope all = new Scope("", Map.of());
        List<Indicator> indicators = List.of(
            new Indicator("activeUsers", "Active users", count("select count(u) from User u where u.active = true", Map.of())),
            new Indicator("publishedOffers", "Published offers", count(
                "select count(j) from JobOffer j where j.status = com.talentmatch.job.JobStatus.PUBLISHED", Map.of())),
            new Indicator("totalApplications", "Applications", count("select count(a) from Application a", Map.of())),
            new Indicator("acceptedApplications", "Hires", countByStatus(all, ApplicationStatus.ACCEPTED)),
            new Indicator("upcomingInterviews", "Upcoming interviews", upcomingInterviews(all)));
        return response(Role.ADMIN, indicators, List.of(
            byStatus(all), perMonth(all), activeUsersByRole()));
    }

    private DashboardResponse recruiter(Long userId) {
        Scope own = new Scope(" and a.jobOffer.recruiter.id = :uid", Map.of("uid", userId));
        List<Indicator> indicators = List.of(
            new Indicator("activeOffers", "My published offers", count(
                "select count(j) from JobOffer j where j.recruiter.id = :uid "
                    + "and j.status = com.talentmatch.job.JobStatus.PUBLISHED", Map.of("uid", userId))),
            new Indicator("receivedApplications", "Applications received", countAll(own)),
            new Indicator("pendingReview", "Waiting for review", countByStatus(own, ApplicationStatus.SUBMITTED)),
            new Indicator("upcomingInterviews", "Upcoming interviews", upcomingInterviews(own)));
        return response(Role.RECRUITER, indicators, List.of(byStatus(own), perMonth(own)));
    }

    private DashboardResponse candidate(Long userId) {
        Scope own = new Scope(" and a.candidate.id = :uid", Map.of("uid", userId));
        long inProgress = countByStatus(own, ApplicationStatus.SUBMITTED) + countByStatus(own, ApplicationStatus.IN_REVIEW)
            + countByStatus(own, ApplicationStatus.INTERVIEW);
        List<Indicator> indicators = List.of(
            new Indicator("submittedApplications", "Applications sent", countAll(own)),
            new Indicator("inProgress", "In progress", inProgress),
            new Indicator("upcomingInterviews", "Upcoming interviews", upcomingInterviews(own)),
            new Indicator("acceptedApplications", "Accepted", countByStatus(own, ApplicationStatus.ACCEPTED)),
            new Indicator("unreadNotifications", "Unread notifications", count(
                "select count(n) from Notification n where n.recipient.id = :uid and n.read = false", Map.of("uid", userId))));
        return response(Role.CANDIDATE, indicators, List.of(byStatus(own)));
    }

    // ---------------------------------------------------------------- queries

    /** Extra JPQL condition on alias "a" (Application) plus its parameters. */
    private record Scope(String condition, Map<String, Object> params) {
    }

    private long countAll(Scope s) {
        return count("select count(a) from Application a where 1 = 1" + s.condition(), s.params());
    }

    private long countByStatus(Scope s, ApplicationStatus status) {
        Map<String, Object> params = new HashMap<>(s.params());
        params.put("status", status);
        return count("select count(a) from Application a where a.status = :status" + s.condition(), params);
    }

    private long upcomingInterviews(Scope s) {
        Map<String, Object> params = new HashMap<>(s.params());
        params.put("now", clock.instant());
        return count("select count(i) from Interview i join i.application a "
            + "where i.status = com.talentmatch.interview.InterviewStatus.SCHEDULED and i.scheduledAt > :now"
            + s.condition(), params);
    }

    private Chart byStatus(Scope s) {
        Map<ApplicationStatus, Long> counts = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus status : ApplicationStatus.values()) {
            counts.put(status, 0L);
        }
        for (Object[] row : rows("select a.status, count(a) from Application a where 1 = 1" + s.condition()
                + " group by a.status", s.params())) {
            counts.put((ApplicationStatus) row[0], (Long) row[1]);
        }
        List<Point> points = counts.entrySet().stream().map(e -> new Point(e.getKey().name(), e.getValue())).toList();
        return new Chart("applicationsByStatus", "Applications by status", "doughnut", points);
    }

    /** Submissions per month over the last 6 months (current month included, empty months = 0). */
    private Chart perMonth(Scope s) {
        YearMonth current = YearMonth.now(clock.withZone(ZoneOffset.UTC));
        YearMonth first = current.minusMonths(MONTHS - 1L);
        Map<String, Object> params = new HashMap<>(s.params());
        params.put("since", first.atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC));
        Map<YearMonth, Long> counts = new HashMap<>();
        for (Object[] row : rows("select extract(year from a.submittedAt), extract(month from a.submittedAt), count(a) "
                + "from Application a where a.submittedAt >= :since" + s.condition()
                + " group by extract(year from a.submittedAt), extract(month from a.submittedAt)", params)) {
            counts.put(YearMonth.of(((Number) row[0]).intValue(), ((Number) row[1]).intValue()), (Long) row[2]);
        }
        List<Point> points = new ArrayList<>();
        for (YearMonth m = first; !m.isAfter(current); m = m.plusMonths(1)) {
            points.add(new Point(m.toString(), counts.getOrDefault(m, 0L)));
        }
        return new Chart("applicationsPerMonth", "Applications per month", "bar", points);
    }

    private Chart activeUsersByRole() {
        Map<Role, Long> counts = new EnumMap<>(Role.class);
        for (Role role : Role.values()) {
            counts.put(role, 0L);
        }
        for (Object[] row : rows("select u.role, count(u) from User u where u.active = true group by u.role", Map.of())) {
            counts.put((Role) row[0], (Long) row[1]);
        }
        return new Chart("activeUsersByRole", "Active users by role", "bar",
            counts.entrySet().stream().map(e -> new Point(e.getKey().name(), e.getValue())).toList());
    }

    private long count(String jpql, Map<String, Object> params) {
        TypedQuery<Long> query = em.createQuery(jpql, Long.class);
        params.forEach(query::setParameter);
        return query.getSingleResult();
    }

    private List<Object[]> rows(String jpql, Map<String, Object> params) {
        TypedQuery<Object[]> query = em.createQuery(jpql, Object[].class);
        params.forEach(query::setParameter);
        return query.getResultList();
    }

    private DashboardResponse response(Role role, List<Indicator> indicators, List<Chart> charts) {
        return new DashboardResponse(role, indicators, charts, Instant.now(clock));
    }
}
