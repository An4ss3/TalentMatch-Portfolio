package com.talentmatch.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.talentmatch.application.dto.ApplicationDetailResponse;
import com.talentmatch.application.dto.ApplicationSummaryResponse;
import com.talentmatch.application.dto.ApplyRequest;
import com.talentmatch.application.dto.HistoryEntryResponse;
import com.talentmatch.common.exception.BadRequestException;
import com.talentmatch.common.exception.ConflictException;
import com.talentmatch.common.exception.NotFoundException;
import com.talentmatch.common.web.PageResponse;
import com.talentmatch.common.web.Paging;
import com.talentmatch.common.web.Specs;
import com.talentmatch.interview.Interview;
import com.talentmatch.interview.InterviewRepository;
import com.talentmatch.interview.InterviewStatus;
import com.talentmatch.interview.dto.InterviewResponse;
import com.talentmatch.job.JobOffer;
import com.talentmatch.job.JobOfferRepository;
import com.talentmatch.job.JobStatus;
import com.talentmatch.notification.NotificationService;
import com.talentmatch.notification.NotificationType;
import com.talentmatch.security.AuthenticatedUser;
import com.talentmatch.user.User;
import com.talentmatch.user.UserRepository;

import jakarta.persistence.criteria.Predicate;

/**
 * Main business process. Every status change writes one history row and one notification in the
 * same transaction. Application events are not duplicated in the audit log.
 */
@Service
public class ApplicationService {

    private static final Map<String, String> SORTABLE = Map.of(
        "submittedAt", "submittedAt", "updatedAt", "updatedAt", "status", "status",
        "candidateName", "candidate.lastName", "jobTitle", "jobOffer.title");

    private final ApplicationRepository applications;
    private final ApplicationStatusHistoryRepository history;
    private final JobOfferRepository jobs;
    private final InterviewRepository interviews;
    private final UserRepository users;
    private final NotificationService notifications;
    private final Clock clock;

    public ApplicationService(ApplicationRepository applications, ApplicationStatusHistoryRepository history,
                              JobOfferRepository jobs, InterviewRepository interviews, UserRepository users,
                              NotificationService notifications, Clock clock) {
        this.applications = applications;
        this.history = history;
        this.jobs = jobs;
        this.interviews = interviews;
        this.users = users;
        this.notifications = notifications;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- apply

    /** Deadline and CLOSED status block new applications only. */
    @Transactional
    public ApplicationDetailResponse apply(ApplyRequest request, AuthenticatedUser me) {
        JobOffer job = jobs.findWithRecruiterById(request.jobOfferId())
            .filter(j -> j.getStatus() != JobStatus.DRAFT)
            .orElseThrow(() -> new NotFoundException("Job offer not found"));
        if (job.getStatus() == JobStatus.CLOSED) {
            throw new ConflictException("This job offer is closed");
        }
        if (!job.isOpenForApplications(LocalDate.now(clock))) {
            throw new ConflictException("The application deadline for this offer has passed");
        }
        if (applications.existsByCandidateIdAndJobOfferId(me.id(), job.getId())) {
            throw new ConflictException("You have already applied to this job offer");
        }
        User candidate = users.findById(me.id()).orElseThrow();
        String letter = request.coverLetter() == null || request.coverLetter().isBlank() ? null : request.coverLetter().trim();
        // A concurrent duplicate is stopped by the UNIQUE constraint and mapped to 409.
        Application application = applications.saveAndFlush(new Application(candidate, job, letter));
        notifications.notify(job.getRecruiter(), NotificationType.APPLICATION_SUBMITTED,
            candidate.getFullName() + " applied to " + label(job), link(application));
        return detail(application, me);
    }

    // ---------------------------------------------------------------- read

    @Transactional(readOnly = true)
    public PageResponse<ApplicationSummaryResponse> search(String q, ApplicationStatus status, Long jobId,
                                                           LocalDate from, LocalDate to, int page, int size,
                                                           String sort, AuthenticatedUser me) {
        Specification<Application> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            var candidate = root.get("candidate");
            var job = root.get("jobOffer");
            if (me.isRecruiter()) p.add(cb.equal(job.get("recruiter").get("id"), me.id()));
            if (me.isCandidate()) p.add(cb.equal(candidate.get("id"), me.id()));
            if (Specs.hasText(q)) {
                p.add(Specs.containsAny(cb, q, candidate.get("firstName"), candidate.get("lastName"),
                    candidate.get("email"), job.get("title"), job.get("reference")));
            }
            if (status != null) p.add(cb.equal(root.get("status"), status));
            if (jobId != null) p.add(cb.equal(job.get("id"), jobId));
            if (from != null) p.add(cb.greaterThanOrEqualTo(root.get("submittedAt"), Specs.startOfDay(from)));
            if (to != null) p.add(cb.lessThan(root.get("submittedAt"), Specs.endOfDay(to)));
            return cb.and(p.toArray(Predicate[]::new));
        };
        return PageResponse.of(
            applications.findAll(spec, Paging.of(page, size, sort, SORTABLE, Sort.by(Sort.Direction.DESC, "submittedAt"))),
            ApplicationSummaryResponse::from);
    }

    @Transactional(readOnly = true)
    public ApplicationDetailResponse get(Long id, AuthenticatedUser me) {
        return detail(findVisible(id, me), me);
    }

    // ---------------------------------------------------------------- transitions

    @Transactional
    public ApplicationDetailResponse changeStatus(Long id, ApplicationStatus target, String comment, AuthenticatedUser me) {
        Application application = findVisible(id, me);
        ApplicationStatus from = application.getStatus();
        if (!ApplicationWorkflow.isAllowed(from, target, me.role())) {
            if (target == ApplicationStatus.INTERVIEW && from == ApplicationStatus.IN_REVIEW && me.isRecruiter()) {
                throw new ConflictException("Schedule an interview to move the application to INTERVIEW");
            }
            throw new ConflictException("Transition from " + from + " to " + target + " is not allowed");
        }
        String trimmed = comment == null || comment.isBlank() ? null : comment.trim();
        if (target == ApplicationStatus.REJECTED && trimmed == null) {
            throw new BadRequestException("A comment is required to reject an application");
        }
        if (target == ApplicationStatus.ACCEPTED) {
            checkCanAccept(application);
        }

        application.changeStatus(target, users.getReferenceById(me.id()), trimmed);
        if (target == ApplicationStatus.REJECTED || target == ApplicationStatus.WITHDRAWN) {
            interviews.findByApplicationIdAndStatus(id, InterviewStatus.SCHEDULED)
                .forEach(i -> i.setStatus(InterviewStatus.CANCELLED));
        }
        applications.saveAndFlush(application); // @Version check: concurrent change -> 409

        JobOffer job = application.getJobOffer();
        if (me.isCandidate()) {
            notifications.notify(job.getRecruiter(), NotificationType.APPLICATION_STATUS_CHANGED,
                application.getCandidate().getFullName() + " withdrew their application to " + label(job),
                link(application));
        } else {
            notifications.notify(application.getCandidate(), NotificationType.APPLICATION_STATUS_CHANGED,
                "Your application to " + label(job) + " is now " + target, link(application));
        }
        return detail(application, me);
    }

    /**
     * Acceptance rules. The offer row is locked first (PESSIMISTIC_WRITE), so concurrent
     * acceptances for the same offer are serialized and the count below is always up to date.
     */
    private void checkCanAccept(Application application) {
        JobOffer job = jobs.findByIdForUpdate(application.getJobOffer().getId()).orElseThrow();
        if (!interviews.existsByApplicationIdAndStatus(application.getId(), InterviewStatus.COMPLETED)) {
            throw new ConflictException("At least one completed interview is required before accepting");
        }
        long accepted = applications.countByJobOfferIdAndStatus(job.getId(), ApplicationStatus.ACCEPTED);
        if (accepted >= job.getPositions()) {
            throw new ConflictException("All " + job.getPositions() + " position(s) of this offer are already filled");
        }
    }

    // ---------------------------------------------------------------- helpers

    /** Scope: admin all, recruiter applications to own offers, candidate own applications; otherwise 404. */
    public Application findVisible(Long id, AuthenticatedUser me) {
        Application a = applications.findDetailedById(id)
            .orElseThrow(() -> new NotFoundException("Application not found"));
        boolean visible = me.isAdmin()
            || (me.isRecruiter() && a.getJobOffer().getRecruiter().getId().equals(me.id()))
            || (me.isCandidate() && a.getCandidate().getId().equals(me.id()));
        if (!visible) {
            throw new NotFoundException("Application not found");
        }
        return a;
    }

    private ApplicationDetailResponse detail(Application a, AuthenticatedUser me) {
        List<HistoryEntryResponse> entries = history.findByApplicationIdOrderByChangedAtAscIdAsc(a.getId()).stream()
            .map(HistoryEntryResponse::from).toList();
        List<Interview> list = interviews.findByApplicationIdOrderByScheduledAtAsc(a.getId());
        boolean evaluation = !me.isCandidate();
        boolean canSchedule = me.isRecruiter() && (a.getStatus() == ApplicationStatus.IN_REVIEW
            || a.getStatus() == ApplicationStatus.INTERVIEW);
        return new ApplicationDetailResponse(ApplicationSummaryResponse.from(a), a.getCoverLetter(), entries,
            list.stream().map(i -> InterviewResponse.from(i, a, evaluation)).toList(),
            ApplicationWorkflow.allowedTargets(a.getStatus(), me.role()), canSchedule);
    }

    public static String label(JobOffer job) {
        return job.getReference() + " " + job.getTitle();
    }

    public static String link(Application application) {
        return "/applications/" + application.getId();
    }
}
