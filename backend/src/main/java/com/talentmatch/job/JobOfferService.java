package com.talentmatch.job;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.talentmatch.application.ApplicationRepository;
import com.talentmatch.application.ApplicationStatus;
import com.talentmatch.audit.AuditService;
import com.talentmatch.common.exception.BadRequestException;
import com.talentmatch.common.exception.ConflictException;
import com.talentmatch.common.exception.NotFoundException;
import com.talentmatch.common.web.PageResponse;
import com.talentmatch.common.web.Paging;
import com.talentmatch.common.web.Specs;
import com.talentmatch.job.dto.JobOfferRequest;
import com.talentmatch.job.dto.JobOfferResponse;
import com.talentmatch.security.AuthenticatedUser;
import com.talentmatch.user.UserRepository;

import jakarta.persistence.criteria.Predicate;

@Service
public class JobOfferService {

    private static final Map<String, String> SORTABLE = Map.of(
        "title", "title", "reference", "reference", "location", "location", "deadline", "deadline",
        "publishedAt", "publishedAt", "createdAt", "createdAt", "status", "status", "salaryMax", "salaryMax");

    private final JobOfferRepository jobs;
    private final ApplicationRepository applications;
    private final UserRepository users;
    private final AuditService audit;
    private final Clock clock;

    public JobOfferService(JobOfferRepository jobs, ApplicationRepository applications, UserRepository users,
                           AuditService audit, Clock clock) {
        this.jobs = jobs;
        this.applications = applications;
        this.users = users;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * Scope: admin sees all offers, recruiters their own, candidates PUBLISHED offers only.
     * Keyword on title, reference, description, department and location; period filter on publication date.
     */
    @Transactional(readOnly = true)
    public PageResponse<JobOfferResponse> search(String q, JobStatus status, ContractType contractType, WorkMode workMode,
                                                 String location, LocalDate from, LocalDate to,
                                                 int page, int size, String sort, AuthenticatedUser me) {
        Specification<JobOffer> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (me.isRecruiter()) p.add(cb.equal(root.get("recruiter").get("id"), me.id()));
            if (me.isCandidate()) p.add(cb.equal(root.get("status"), JobStatus.PUBLISHED));
            if (Specs.hasText(q)) {
                p.add(Specs.containsAny(cb, q, root.get("title"), root.get("reference"), root.get("description"),
                    root.get("department"), root.get("location")));
            }
            if (status != null) p.add(cb.equal(root.get("status"), status));
            if (contractType != null) p.add(cb.equal(root.get("contractType"), contractType));
            if (workMode != null) p.add(cb.equal(root.get("workMode"), workMode));
            if (Specs.hasText(location)) p.add(Specs.containsAny(cb, location, root.get("location")));
            if (from != null) p.add(cb.greaterThanOrEqualTo(root.get("publishedAt"), Specs.startOfDay(from)));
            if (to != null) p.add(cb.lessThan(root.get("publishedAt"), Specs.endOfDay(to)));
            return cb.and(p.toArray(Predicate[]::new));
        };
        LocalDate today = today();
        return PageResponse.of(
            jobs.findAll(spec, Paging.of(page, size, sort, SORTABLE, Sort.by(Sort.Direction.DESC, "createdAt"))),
            j -> JobOfferResponse.from(j, today));
    }

    /** Candidates may also open a CLOSED offer they applied to. */
    @Transactional(readOnly = true)
    public JobOfferResponse get(Long id, AuthenticatedUser me) {
        JobOffer job = jobs.findWithRecruiterById(id).orElseThrow(JobOfferService::notFound);
        boolean visible = me.isAdmin()
            || (me.isRecruiter() && isOwner(job, me))
            || (me.isCandidate() && (job.getStatus() == JobStatus.PUBLISHED
                || (job.getStatus() == JobStatus.CLOSED && applications.existsByCandidateIdAndJobOfferId(me.id(), id))));
        if (!visible) {
            throw notFound();
        }
        return JobOfferResponse.from(job, today());
    }

    @Transactional
    public JobOfferResponse create(JobOfferRequest r, AuthenticatedUser me) {
        validateDeadline(r.deadline(), null);
        JobOffer job = new JobOffer(nextReference(), r.title().trim(), r.description().trim(), r.location().trim(),
            r.contractType(), r.workMode(), users.getReferenceById(me.id()));
        apply(job, r);
        jobs.saveAndFlush(job);
        audit.record(me.id(), "JOB_CREATED", "JobOffer", job.getId(), job.getReference());
        return JobOfferResponse.from(jobs.findWithRecruiterById(job.getId()).orElseThrow(), today());
    }

    @Transactional
    public JobOfferResponse update(Long id, JobOfferRequest r, AuthenticatedUser me) {
        JobOffer job = findOwned(id, me);
        if (job.getStatus() == JobStatus.CLOSED) {
            throw new ConflictException("A closed job offer cannot be modified");
        }
        validateDeadline(r.deadline(), job.getDeadline());
        long accepted = applications.countByJobOfferIdAndStatus(id, ApplicationStatus.ACCEPTED);
        if (r.positions() < accepted) {
            throw new ConflictException("Positions cannot be lower than the " + accepted + " candidate(s) already accepted");
        }
        job.setTitle(r.title().trim());
        job.setDescription(r.description().trim());
        job.setLocation(r.location().trim());
        job.setContractType(r.contractType());
        job.setWorkMode(r.workMode());
        apply(job, r);
        jobs.flush();
        audit.record(me.id(), "JOB_UPDATED", "JobOffer", job.getId(), job.getReference());
        return JobOfferResponse.from(job, today());
    }

    /**
     * DRAFT -> PUBLISHED (owner; deadline today or later) and PUBLISHED -> CLOSED (owner or admin).
     * Closing blocks new applications only; existing applications stay processable.
     */
    @Transactional
    public JobOfferResponse changeStatus(Long id, JobStatus target, AuthenticatedUser me) {
        JobOffer job = jobs.findWithRecruiterById(id).orElseThrow(JobOfferService::notFound);
        boolean owner = me.isRecruiter() && isOwner(job, me);
        if (!owner && !me.isAdmin()) {
            throw notFound();
        }
        if (target == JobStatus.PUBLISHED && job.getStatus() == JobStatus.DRAFT && owner) {
            if (job.getDeadline() != null && job.getDeadline().isBefore(today())) {
                throw new ConflictException("The deadline is in the past. Update it before publishing");
            }
            job.setStatus(JobStatus.PUBLISHED);
            job.setPublishedAt(clock.instant());
            audit.record(me.id(), "JOB_PUBLISHED", "JobOffer", job.getId(), job.getReference());
        } else if (target == JobStatus.CLOSED && job.getStatus() == JobStatus.PUBLISHED) {
            job.setStatus(JobStatus.CLOSED);
            audit.record(me.id(), "JOB_CLOSED", "JobOffer", job.getId(), job.getReference());
        } else {
            throw new ConflictException("Cannot change the offer from " + job.getStatus() + " to " + target);
        }
        jobs.flush();
        return JobOfferResponse.from(job, today());
    }

    @Transactional
    public void delete(Long id, AuthenticatedUser me) {
        JobOffer job = findOwned(id, me);
        if (applications.existsByJobOfferId(id)) {
            throw new ConflictException("This offer has applications and cannot be deleted. Close it instead");
        }
        jobs.delete(job);
        jobs.flush();
        audit.record(me.id(), "JOB_DELETED", "JobOffer", id, job.getReference());
    }

    private JobOffer findOwned(Long id, AuthenticatedUser me) {
        JobOffer job = jobs.findWithRecruiterById(id).orElseThrow(JobOfferService::notFound);
        if (!isOwner(job, me)) {
            throw notFound();
        }
        return job;
    }

    private void validateDeadline(LocalDate deadline, LocalDate current) {
        if (deadline != null && deadline.isBefore(today()) && !Objects.equals(deadline, current)) {
            throw new BadRequestException("The deadline cannot be in the past");
        }
    }

    private static void apply(JobOffer job, JobOfferRequest r) {
        job.setDepartment(r.department() == null || r.department().isBlank() ? null : r.department().trim());
        job.setSalaryMin(r.salaryMin());
        job.setSalaryMax(r.salaryMax());
        job.setPositions(r.positions());
        job.setDeadline(r.deadline());
    }

    /** JOB-<year>-<4-digit sequence>. The UNIQUE constraint turns a rare race into a 409. */
    private String nextReference() {
        String prefix = "JOB-" + today().getYear() + "-";
        String max = jobs.findMaxReference(prefix + "%");
        int next = max == null ? 1 : Integer.parseInt(max.substring(prefix.length())) + 1;
        return prefix + String.format("%04d", next);
    }

    private static boolean isOwner(JobOffer job, AuthenticatedUser me) {
        return job.getRecruiter().getId().equals(me.id());
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Job offer not found");
    }
}