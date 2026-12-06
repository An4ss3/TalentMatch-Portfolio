package com.talentmatch.application;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.talentmatch.common.persistence.BaseEntity;
import com.talentmatch.interview.Interview;
import com.talentmatch.job.JobOffer;
import com.talentmatch.user.User;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** A candidate's application to a job offer. One per (candidate, job offer). */
@Entity
@Table(name = "applications")
public class Application extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id", nullable = false, updatable = false)
    private User candidate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_offer_id", nullable = false, updatable = false)
    private JobOffer jobOffer;

    @Column(name = "cover_letter", length = 4000)
    private String coverLetter;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationStatus status = ApplicationStatus.SUBMITTED;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Optimistic lock: concurrent status changes of the same application fail with 409. */
    @Version
    @Column(nullable = false)
    private long version;

    /** History is part of the application aggregate. */
    @OneToMany(mappedBy = "application", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("changedAt ASC, id ASC")
    private List<ApplicationStatusHistory> history = new ArrayList<>();

    /** Interviews have their own lifecycle: no cascade. */
    @OneToMany(mappedBy = "application")
    @OrderBy("scheduledAt ASC")
    private List<Interview> interviews = new ArrayList<>();

    protected Application() {
    }

    /** Creates a SUBMITTED application with its first history entry (from = null). */
    public Application(User candidate, JobOffer jobOffer, String coverLetter) {
        this.candidate = candidate;
        this.jobOffer = jobOffer;
        this.coverLetter = coverLetter;
        this.history.add(new ApplicationStatusHistory(this, null, ApplicationStatus.SUBMITTED, candidate, null));
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (submittedAt == null) {
            submittedAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    /**
     * Applies a status change and records it in the history (both association sides in sync).
     * Transition rules are checked by the service layer (Phase 4) before calling this.
     */
    public ApplicationStatusHistory changeStatus(ApplicationStatus newStatus, User author, String comment) {
        ApplicationStatusHistory entry = new ApplicationStatusHistory(this, status, newStatus, author, comment);
        history.add(entry);
        status = newStatus;
        return entry;
    }

    public User getCandidate() { return candidate; }
    public JobOffer getJobOffer() { return jobOffer; }
    public String getCoverLetter() { return coverLetter; }
    public void setCoverLetter(String coverLetter) { this.coverLetter = coverLetter; }
    public ApplicationStatus getStatus() { return status; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
    public List<ApplicationStatusHistory> getHistory() { return Collections.unmodifiableList(history); }
    public List<Interview> getInterviews() { return Collections.unmodifiableList(interviews); }
}
