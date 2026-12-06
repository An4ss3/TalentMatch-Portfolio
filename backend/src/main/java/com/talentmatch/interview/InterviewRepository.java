package com.talentmatch.interview;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InterviewRepository extends JpaRepository<Interview, Long>, JpaSpecificationExecutor<Interview> {

    @Override
    @EntityGraph(attributePaths = { "application", "application.candidate", "application.jobOffer", "interviewer" })
    Page<Interview> findAll(Specification<Interview> spec, Pageable pageable);

    @EntityGraph(attributePaths = { "application", "application.candidate", "application.jobOffer",
        "application.jobOffer.recruiter", "interviewer" })
    java.util.Optional<Interview> findDetailedById(Long id);

    @EntityGraph(attributePaths = "interviewer")
    List<Interview> findByApplicationIdOrderByScheduledAtAsc(Long applicationId);

    List<Interview> findByApplicationIdAndStatus(Long applicationId, InterviewStatus status);

    boolean existsByApplicationIdAndStatus(Long applicationId, InterviewStatus status);

    /**
     * SCHEDULED interviews of the interviewer or the candidate starting in [windowStart, end).
     * windowStart = requested start minus the maximum duration; exact overlap is checked in Java.
     */
    @Query("""
        select i from Interview i
        where i.status = com.talentmatch.interview.InterviewStatus.SCHEDULED
          and (i.interviewer.id = :interviewerId or i.application.candidate.id = :candidateId)
          and i.scheduledAt >= :windowStart and i.scheduledAt < :end
          and i.id <> :excludeId""")
    List<Interview> findScheduledNear(@Param("interviewerId") Long interviewerId, @Param("candidateId") Long candidateId,
                                      @Param("windowStart") Instant windowStart, @Param("end") Instant end,
                                      @Param("excludeId") Long excludeId);
}