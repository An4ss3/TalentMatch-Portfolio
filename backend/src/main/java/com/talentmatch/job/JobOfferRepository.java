package com.talentmatch.job;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface JobOfferRepository extends JpaRepository<JobOffer, Long>, JpaSpecificationExecutor<JobOffer> {

    @Override
    @EntityGraph(attributePaths = "recruiter")
    Page<JobOffer> findAll(Specification<JobOffer> spec, Pageable pageable);

    @EntityGraph(attributePaths = "recruiter")
    Optional<JobOffer> findWithRecruiterById(Long id);

    /**
     * Locks the offer row until the end of the transaction (SQL Server UPDLOCK/ROWLOCK).
     * Used before accepting a candidate so that concurrent acceptances cannot exceed the positions.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select j from JobOffer j where j.id = :id")
    Optional<JobOffer> findByIdForUpdate(@Param("id") Long id);

    @Query("select max(j.reference) from JobOffer j where j.reference like :prefix")
    String findMaxReference(@Param("prefix") String prefix);

    boolean existsByReference(String reference);

    long countByStatus(JobStatus status);
}