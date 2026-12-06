package com.talentmatch.business;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import com.talentmatch.TestProperties;
import com.talentmatch.application.Application;
import com.talentmatch.application.ApplicationRepository;
import com.talentmatch.application.ApplicationService;
import com.talentmatch.application.ApplicationStatus;
import com.talentmatch.common.exception.ConflictException;
import com.talentmatch.interview.Interview;
import com.talentmatch.interview.InterviewRepository;
import com.talentmatch.interview.InterviewStatus;
import com.talentmatch.interview.InterviewType;
import com.talentmatch.job.ContractType;
import com.talentmatch.job.JobOffer;
import com.talentmatch.job.JobOfferRepository;
import com.talentmatch.job.JobStatus;
import com.talentmatch.job.WorkMode;
import com.talentmatch.security.AuthenticatedUser;
import com.talentmatch.user.User;
import com.talentmatch.user.UserRepository;

/**
 * Two recruiter requests accept two different candidates at the same time for an offer with one
 * position. Data is committed (real concurrent transactions) and removed afterwards.
 */
@SpringBootTest(properties = TestProperties.JWT_SECRET)
@ActiveProfiles("test")
class AcceptanceConcurrencyTest {

    private static final String REFERENCE = "JOB-TEST-CONC";

    @Autowired ApplicationService applicationService;
    @Autowired UserRepository users;
    @Autowired JobOfferRepository jobs;
    @Autowired ApplicationRepository applications;
    @Autowired InterviewRepository interviews;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        com.talentmatch.TestDatabaseGuard.assertTestDatabase(jdbc);
        String apps = "SELECT a.id FROM applications a JOIN job_offers j ON j.id = a.job_offer_id WHERE j.reference = '" + REFERENCE + "'";
        jdbc.update("DELETE FROM notifications WHERE link IN (SELECT '/applications/' + CAST(id AS NVARCHAR(20)) FROM (" + apps + ") x)");
        jdbc.update("DELETE FROM interviews WHERE application_id IN (" + apps + ")");
        jdbc.update("DELETE FROM application_status_history WHERE application_id IN (" + apps + ")");
        jdbc.update("DELETE FROM applications WHERE id IN (" + apps + ")");
        jdbc.update("DELETE FROM job_offers WHERE reference = ?", REFERENCE);
    }

    @Test
    void concurrentAcceptancesCannotExceedPositions() throws Exception {
        User sara = users.findByEmailIgnoreCase("sara.benali@talentmatch.local").orElseThrow();
        List<Long> ids = tx.execute(status -> {
            JobOffer job = new JobOffer(REFERENCE, "Concurrency test", "One position only", "Rabat",
                ContractType.CDI, WorkMode.ONSITE, sara);
            job.setStatus(JobStatus.PUBLISHED);
            job.setPublishedAt(Instant.now());
            job.setPositions(1);
            jobs.save(job);
            List<Long> result = new ArrayList<>();
            for (String email : List.of("adam.berrada@mail.local", "mehdi.alaoui@mail.local")) {
                Application a = new Application(users.findByEmailIgnoreCase(email).orElseThrow(), job, null);
                a.changeStatus(ApplicationStatus.IN_REVIEW, sara, null);
                a.changeStatus(ApplicationStatus.INTERVIEW, sara, null);
                applications.save(a);
                Interview i = new Interview(a, sara, Instant.now().minus(1, ChronoUnit.DAYS), 60, InterviewType.VIDEO, null);
                i.setStatus(InterviewStatus.COMPLETED);
                i.setRating(4);
                i.setFeedback("Good");
                interviews.save(i);
                result.add(a.getId());
            }
            return result;
        });

        AuthenticatedUser recruiter = new AuthenticatedUser(sara.getId(), sara.getEmail(), sara.getRole());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Future<String>> results = new ArrayList<>();
        for (Long id : ids) {
            results.add(pool.submit(() -> {
                start.await();
                try {
                    applicationService.changeStatus(id, ApplicationStatus.ACCEPTED, null, recruiter);
                    return "ACCEPTED";
                } catch (ConflictException e) {
                    return "CONFLICT";
                }
            }));
        }
        start.countDown();
        List<String> outcomes = new ArrayList<>();
        for (Future<String> f : results) {
            outcomes.add(f.get(30, TimeUnit.SECONDS));
        }
        pool.shutdown();

        assertThat(outcomes).containsExactlyInAnyOrder("ACCEPTED", "CONFLICT");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM applications a JOIN job_offers j ON j.id = a.job_offer_id "
            + "WHERE j.reference = ? AND a.status = 'ACCEPTED'", Integer.class, REFERENCE)).isEqualTo(1);
    }
}
