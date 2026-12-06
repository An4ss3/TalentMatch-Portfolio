package com.talentmatch.application;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ApplicationRepository extends JpaRepository<Application, Long>, JpaSpecificationExecutor<Application> {

    @Override
    @EntityGraph(attributePaths = { "candidate", "jobOffer", "jobOffer.recruiter" })
    Page<Application> findAll(Specification<Application> spec, Pageable pageable);

    @EntityGraph(attributePaths = { "candidate", "jobOffer", "jobOffer.recruiter" })
    Optional<Application> findDetailedById(Long id);

    boolean existsByCandidateIdAndJobOfferId(Long candidateId, Long jobOfferId);

    boolean existsByJobOfferId(Long jobOfferId);

    boolean existsByCandidateIdAndJobOfferRecruiterId(Long candidateId, Long recruiterId);

    long countByJobOfferIdAndStatus(Long jobOfferId, ApplicationStatus status);
}