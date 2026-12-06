package com.talentmatch.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import com.talentmatch.TestProperties;
import com.talentmatch.application.Application;
import com.talentmatch.application.ApplicationRepository;
import com.talentmatch.application.ApplicationStatus;
import com.talentmatch.application.ApplicationStatusHistoryRepository;
import com.talentmatch.candidate.CandidateProfileRepository;
import com.talentmatch.interview.Interview;
import com.talentmatch.interview.InterviewRepository;
import com.talentmatch.interview.InterviewStatus;
import com.talentmatch.interview.InterviewType;
import com.talentmatch.job.ContractType;
import com.talentmatch.job.JobOffer;
import com.talentmatch.job.JobOfferRepository;
import com.talentmatch.job.JobStatus;
import com.talentmatch.job.WorkMode;
import com.talentmatch.notification.NotificationRepository;
import com.talentmatch.user.Role;
import com.talentmatch.user.User;
import com.talentmatch.user.UserRepository;

import jakarta.persistence.EntityManager;

/**
 * Runs against the local TalentMatch database (Flyway schema + demo seed).
 * Every test is rolled back, so the demo data is never changed.
 */
@SpringBootTest(properties = TestProperties.JWT_SECRET)
@ActiveProfiles("test")
@Transactional
class PersistenceIntegrationTest {

    @Autowired UserRepository users;
    @Autowired CandidateProfileRepository profiles;
    @Autowired JobOfferRepository jobs;
    @Autowired ApplicationRepository applications;
    @Autowired ApplicationStatusHistoryRepository history;
    @Autowired InterviewRepository interviews;
    @Autowired NotificationRepository notifications;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;

    // ---------------------------------------------------------------- seed data

    @Test
    void seedContainsAllRolesAndEntities() {
        assertThat(users.countByRole(Role.ADMIN)).isEqualTo(1);
        assertThat(users.countByRole(Role.RECRUITER)).isEqualTo(3);
        assertThat(users.countByRole(Role.CANDIDATE)).isEqualTo(10);
        assertThat(profiles.count()).isEqualTo(10);
        assertThat(jobs.countByStatus(JobStatus.PUBLISHED)).isEqualTo(7);
        assertThat(applications.count()).isEqualTo(40);
        assertThat(interviews.count()).isEqualTo(17);
        assertThat(users.findByEmailIgnoreCase("rania.lahlou@mail.local")).get()
            .extracting(User::isActive).isEqualTo(false);
    }

    @Test
    void seedHistoryMatchesEveryApplicationStatus() {
        Integer mismatches = jdbc.queryForObject("""
            SELECT COUNT(*) FROM applications a
            CROSS APPLY (SELECT TOP 1 h.to_status FROM application_status_history h
                         WHERE h.application_id = a.id ORDER BY h.changed_at DESC, h.id DESC) last
            WHERE last.to_status <> a.status""", Integer.class);
        Integer withoutSubmission = jdbc.queryForObject("""
            SELECT COUNT(*) FROM applications a WHERE NOT EXISTS (
              SELECT 1 FROM application_status_history h
              WHERE h.application_id = a.id AND h.from_status IS NULL AND h.to_status = 'SUBMITTED')""", Integer.class);
        assertThat(mismatches).isZero();
        assertThat(withoutSubmission).isZero();
    }

    @Test
    void seedRespectsBusinessRules() {
        Integer overCapacity = jdbc.queryForObject("""
            SELECT COUNT(*) FROM job_offers j
            WHERE (SELECT COUNT(*) FROM applications a WHERE a.job_offer_id = j.id AND a.status = 'ACCEPTED') > j.positions""",
            Integer.class);
        Integer acceptedWithoutCompletedInterview = jdbc.queryForObject("""
            SELECT COUNT(*) FROM applications a WHERE a.status = 'ACCEPTED' AND NOT EXISTS (
              SELECT 1 FROM interviews i WHERE i.application_id = a.id AND i.status = 'COMPLETED')""", Integer.class);
        Integer appliedBeforePublication = jdbc.queryForObject("""
            SELECT COUNT(*) FROM applications a JOIN job_offers j ON j.id = a.job_offer_id
            WHERE j.published_at IS NULL OR a.submitted_at < j.published_at""", Integer.class);
        assertThat(overCapacity).isZero();
        assertThat(acceptedWithoutCompletedInterview).isZero();
        assertThat(appliedBeforePublication).isZero();
    }

    // ---------------------------------------------------------------- relationships

    @Test
    void persistsApplicationAggregateWithHistoryAndInterviews() {
        User recruiter = users.findByEmailIgnoreCase("sara.benali@talentmatch.local").orElseThrow();
        User candidate = users.findByEmailIgnoreCase("adam.berrada@mail.local").orElseThrow();
        JobOffer job = publishedJob("JOB-TEST-0001", recruiter);
        jobs.saveAndFlush(job);

        Application application = applications.saveAndFlush(new Application(candidate, job, "Motivated"));
        application.changeStatus(ApplicationStatus.IN_REVIEW, recruiter, null);
        interviews.save(new Interview(application, recruiter, Instant.now().plus(2, ChronoUnit.DAYS), 60,
            InterviewType.VIDEO, "https://meet.example/1"));
        application.changeStatus(ApplicationStatus.INTERVIEW, recruiter, "First interview scheduled");
        em.flush();
        em.clear();

        Application reloaded = applications.findDetailedById(application.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(ApplicationStatus.INTERVIEW);
        assertThat(reloaded.getCandidate().getEmail()).isEqualTo("adam.berrada@mail.local");
        assertThat(reloaded.getJobOffer().getRecruiter().getId()).isEqualTo(recruiter.getId());
        assertThat(reloaded.getInterviews()).hasSize(1);
        assertThat(history.findByApplicationIdOrderByChangedAtAscIdAsc(application.getId()))
            .extracting(h -> h.getFromStatus() + ">" + h.getToStatus())
            .containsExactly("null>SUBMITTED", "SUBMITTED>IN_REVIEW", "IN_REVIEW>INTERVIEW");
        assertThat(reloaded.getVersion()).isPositive();
    }

    @Test
    void candidateProfileIsLinkedOneToOneToItsUser() {
        User candidate = users.findByEmailIgnoreCase("yassine.amrani@mail.local").orElseThrow();
        assertThat(profiles.findByUserId(candidate.getId())).get()
            .satisfies(p -> assertThat(p.getUser().getId()).isEqualTo(candidate.getId()));
    }

    @Test
    void unreadNotificationsAreCountedPerRecipient() {
        User recruiter = users.findByEmailIgnoreCase("sara.benali@talentmatch.local").orElseThrow();
        assertThat(notifications.countByRecipientIdAndReadFalse(recruiter.getId())).isEqualTo(2);
    }

    @Test
    void jobOfferCanBeLockedForCapacityChecks() {
        JobOffer job = jobs.findByIdForUpdate(1L).orElseThrow();
        assertThat(applications.countByJobOfferIdAndStatus(job.getId(), ApplicationStatus.ACCEPTED))
            .isLessThanOrEqualTo(job.getPositions());
    }

    // ---------------------------------------------------------------- integrity constraints

    @Test
    void emailIsUniqueCaseInsensitively() {
        User duplicate = new User("ADMIN@talentmatch.local", "hash", "Dup", "Licate", Role.ADMIN);
        assertThatThrownBy(() -> users.saveAndFlush(duplicate)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void candidateCannotApplyTwiceToTheSameOffer() {
        Application existing = applications.findDetailedById(1L).orElseThrow();
        Application duplicate = new Application(existing.getCandidate(), existing.getJobOffer(), null);
        assertThat(applications.existsByCandidateIdAndJobOfferId(
            existing.getCandidate().getId(), existing.getJobOffer().getId())).isTrue();
        assertThatThrownBy(() -> applications.saveAndFlush(duplicate))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void salaryRangeMustBeConsistent() {
        User recruiter = users.findByEmailIgnoreCase("sara.benali@talentmatch.local").orElseThrow();
        JobOffer job = publishedJob("JOB-TEST-0002", recruiter);
        job.setSalaryMin(20000);
        job.setSalaryMax(10000);
        assertThatThrownBy(() -> jobs.saveAndFlush(job)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void jobReferenceIsUnique() {
        User recruiter = users.findByEmailIgnoreCase("sara.benali@talentmatch.local").orElseThrow();
        JobOffer job = publishedJob("JOB-2026-0001", recruiter);
        assertThatThrownBy(() -> jobs.saveAndFlush(job)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void jobOfferWithApplicationsCannotBeDeleted() {
        JobOffer job = jobs.findById(1L).orElseThrow();
        assertThat(applications.existsByJobOfferId(job.getId())).isTrue();
        jobs.delete(job);
        assertThatThrownBy(() -> jobs.flush()).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void completedInterviewRequiresRatingAndFeedback() {
        Interview interview = interviews.findByApplicationIdAndStatus(12L, InterviewStatus.SCHEDULED).get(0);
        interview.setStatus(InterviewStatus.COMPLETED);
        assertThatThrownBy(() -> interviews.saveAndFlush(interview))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static JobOffer publishedJob(String reference, User recruiter) {
        JobOffer job = new JobOffer(reference, "Test offer", "Test description", "Casablanca",
            ContractType.CDI, WorkMode.HYBRID, recruiter);
        job.setStatus(JobStatus.PUBLISHED);
        job.setPublishedAt(Instant.now());
        return job;
    }
}