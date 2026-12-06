package com.talentmatch.interview;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.talentmatch.application.Application;
import com.talentmatch.application.ApplicationService;
import com.talentmatch.application.ApplicationStatus;
import com.talentmatch.audit.AuditService;
import com.talentmatch.common.exception.BadRequestException;
import com.talentmatch.common.exception.ConflictException;
import com.talentmatch.common.exception.NotFoundException;
import com.talentmatch.common.web.PageResponse;
import com.talentmatch.common.web.Paging;
import com.talentmatch.common.web.Specs;
import com.talentmatch.interview.dto.CompleteInterviewRequest;
import com.talentmatch.interview.dto.InterviewRequest;
import com.talentmatch.interview.dto.InterviewResponse;
import com.talentmatch.notification.NotificationService;
import com.talentmatch.notification.NotificationType;
import com.talentmatch.security.AuthenticatedUser;
import com.talentmatch.user.User;
import com.talentmatch.user.UserRepository;

import jakarta.persistence.criteria.Predicate;

@Service
public class InterviewService {

    private static final int MAX_DURATION_MINUTES = 240;
    private static final DateTimeFormatter WHEN =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC);
    private static final Map<String, String> SORTABLE = Map.of("scheduledAt", "scheduledAt", "status", "status");

    private final InterviewRepository interviews;
    private final ApplicationService applicationService;
    private final UserRepository users;
    private final NotificationService notifications;
    private final AuditService audit;
    private final Clock clock;

    public InterviewService(InterviewRepository interviews, ApplicationService applicationService, UserRepository users,
                            NotificationService notifications, AuditService audit, Clock clock) {
        this.interviews = interviews;
        this.applicationService = applicationService;
        this.users = users;
        this.notifications = notifications;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * Schedules an interview for an IN_REVIEW or INTERVIEW application of the recruiter's offer
     * (also after the offer deadline or closing). The first interview moves the application to
     * INTERVIEW in the same transaction.
     */
    @Transactional
    public InterviewResponse schedule(Long applicationId, InterviewRequest r, AuthenticatedUser me) {
        Application application = applicationService.findVisible(applicationId, me);
        if (application.getStatus() != ApplicationStatus.IN_REVIEW
                && application.getStatus() != ApplicationStatus.INTERVIEW) {
            throw new ConflictException("Interviews can only be scheduled for applications IN_REVIEW or INTERVIEW");
        }
        User interviewer = checkSlot(application, r, -1L, me);
        Interview interview = interviews.save(new Interview(application, interviewer, r.scheduledAt(),
            r.durationMinutes(), r.type(), trim(r.locationOrLink())));
        if (application.getStatus() == ApplicationStatus.IN_REVIEW) {
            application.changeStatus(ApplicationStatus.INTERVIEW, interviewer, "First interview scheduled");
        }
        interviews.flush();
        notifications.notify(application.getCandidate(), NotificationType.INTERVIEW_SCHEDULED,
            "Interview scheduled on " + WHEN.format(r.scheduledAt()) + " for "
                + ApplicationService.label(application.getJobOffer()),
            ApplicationService.link(application));
        audit.record(me.id(), "INTERVIEW_SCHEDULED", "Interview", interview.getId(),
            "Application " + applicationId + " at " + r.scheduledAt());
        return InterviewResponse.from(interview, application, true);
    }

    @Transactional
    public InterviewResponse reschedule(Long id, InterviewRequest r, AuthenticatedUser me) {
        Interview interview = findOwnedScheduled(id, me);
        Application application = interview.getApplication();
        checkSlot(application, r, id, me);
        interview.setScheduledAt(r.scheduledAt());
        interview.setDurationMinutes(r.durationMinutes());
        interview.setType(r.type());
        interview.setLocationOrLink(trim(r.locationOrLink()));
        interviews.flush();
        notifications.notify(application.getCandidate(), NotificationType.INTERVIEW_RESCHEDULED,
            "Interview for " + ApplicationService.label(application.getJobOffer()) + " moved to "
                + WHEN.format(r.scheduledAt()),
            ApplicationService.link(application));
        audit.record(me.id(), "INTERVIEW_RESCHEDULED", "Interview", id, "New time " + r.scheduledAt());
        return InterviewResponse.from(interview, true);
    }

    @Transactional
    public InterviewResponse complete(Long id, CompleteInterviewRequest r, AuthenticatedUser me) {
        Interview interview = findOwnedScheduled(id, me);
        if (interview.getScheduledAt().isAfter(clock.instant())) {
            throw new ConflictException("An interview cannot be completed before it takes place");
        }
        interview.setStatus(InterviewStatus.COMPLETED);
        interview.setRating(r.rating());
        interview.setFeedback(r.feedback().trim());
        interviews.flush();
        audit.record(me.id(), "INTERVIEW_COMPLETED", "Interview", id, "Rating " + r.rating() + "/5");
        return InterviewResponse.from(interview, true);
    }

    @Transactional
    public InterviewResponse cancel(Long id, AuthenticatedUser me) {
        Interview interview = findOwnedScheduled(id, me);
        interview.setStatus(InterviewStatus.CANCELLED);
        interviews.flush();
        Application application = interview.getApplication();
        notifications.notify(application.getCandidate(), NotificationType.INTERVIEW_CANCELLED,
            "Your interview of " + WHEN.format(interview.getScheduledAt()) + " for "
                + ApplicationService.label(application.getJobOffer()) + " was cancelled",
            ApplicationService.link(application));
        audit.record(me.id(), "INTERVIEW_CANCELLED", "Interview", id, null);
        return InterviewResponse.from(interview, true);
    }

    /** Scope: admin all, recruiter interviews of own offers, candidate own interviews (without evaluation). */
    @Transactional(readOnly = true)
    public PageResponse<InterviewResponse> search(InterviewStatus status, LocalDate from, LocalDate to,
                                                  int page, int size, String sort, AuthenticatedUser me) {
        Specification<Interview> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            var application = root.get("application");
            if (me.isRecruiter()) p.add(cb.equal(application.get("jobOffer").get("recruiter").get("id"), me.id()));
            if (me.isCandidate()) p.add(cb.equal(application.get("candidate").get("id"), me.id()));
            if (status != null) p.add(cb.equal(root.get("status"), status));
            if (from != null) p.add(cb.greaterThanOrEqualTo(root.get("scheduledAt"), Specs.startOfDay(from)));
            if (to != null) p.add(cb.lessThan(root.get("scheduledAt"), Specs.endOfDay(to)));
            return cb.and(p.toArray(Predicate[]::new));
        };
        boolean evaluation = !me.isCandidate();
        return PageResponse.of(
            interviews.findAll(spec, Paging.of(page, size, sort, SORTABLE, Sort.by(Sort.Direction.ASC, "scheduledAt"))),
            i -> InterviewResponse.from(i, evaluation));
    }

    /**
     * Date and availability rules. Both participants' user rows are locked (ordered by id to avoid
     * deadlocks) so two concurrent bookings cannot both pass the overlap check.
     */
    private User checkSlot(Application application, InterviewRequest r, Long excludeId, AuthenticatedUser me) {
        Instant start = r.scheduledAt();
        if (!start.isAfter(clock.instant())) {
            throw new BadRequestException("The interview must be scheduled in the future");
        }
        Long candidateId = application.getCandidate().getId();
        users.findByIdForUpdate(Math.min(me.id(), candidateId));
        users.findByIdForUpdate(Math.max(me.id(), candidateId));

        Instant end = start.plusSeconds(r.durationMinutes() * 60L);
        List<Interview> near = interviews.findScheduledNear(me.id(), candidateId,
            start.minusSeconds(MAX_DURATION_MINUTES * 60L), end, excludeId);
        for (Interview other : near) {
            if (other.getScheduledAt().isBefore(end) && other.getEndsAt().isAfter(start)) {
                boolean interviewerBusy = other.getInterviewer().getId().equals(me.id());
                throw new ConflictException((interviewerBusy ? "You already have" : "The candidate already has")
                    + " an interview at " + WHEN.format(other.getScheduledAt()) + " that overlaps this slot");
            }
        }
        return users.getReferenceById(me.id());
    }

    private Interview findOwnedScheduled(Long id, AuthenticatedUser me) {
        Interview interview = interviews.findDetailedById(id)
            .filter(i -> i.getApplication().getJobOffer().getRecruiter().getId().equals(me.id()))
            .orElseThrow(() -> new NotFoundException("Interview not found"));
        if (interview.getStatus() != InterviewStatus.SCHEDULED) {
            throw new ConflictException("Only a SCHEDULED interview can be changed (current: "
                + interview.getStatus() + ")");
        }
        return interview;
    }

    private static String trim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
