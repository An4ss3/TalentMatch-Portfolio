package com.talentmatch.candidate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.talentmatch.application.ApplicationRepository;
import com.talentmatch.candidate.dto.CandidateProfileRequest;
import com.talentmatch.candidate.dto.CandidateProfileResponse;
import com.talentmatch.common.exception.NotFoundException;
import com.talentmatch.security.AuthenticatedUser;

@Service
public class CandidateProfileService {

    private final CandidateProfileRepository profiles;
    private final ApplicationRepository applications;

    public CandidateProfileService(CandidateProfileRepository profiles, ApplicationRepository applications) {
        this.profiles = profiles;
        this.applications = applications;
    }

    @Transactional(readOnly = true)
    public CandidateProfileResponse getMine(AuthenticatedUser me) {
        return CandidateProfileResponse.from(findByUser(me.id()));
    }

    @Transactional
    public CandidateProfileResponse updateMine(AuthenticatedUser me, CandidateProfileRequest r) {
        CandidateProfile p = findByUser(me.id());
        p.setHeadline(trim(r.headline()));
        p.setSummary(trim(r.summary()));
        p.setSkills(trim(r.skills()));
        p.setYearsExperience(r.yearsExperience());
        p.setEducationLevel(r.educationLevel());
        p.setCity(trim(r.city()));
        p.setLinkedinUrl(trim(r.linkedinUrl()));
        profiles.flush();
        return CandidateProfileResponse.from(p);
    }

    /**
     * Admin: any profile. Recruiter: only candidates who applied to one of their offers.
     * Candidate: only their own. Otherwise 404 (no existence leak).
     */
    @Transactional(readOnly = true)
    public CandidateProfileResponse get(Long candidateUserId, AuthenticatedUser me) {
        boolean allowed = me.isAdmin()
            || (me.isCandidate() && me.id().equals(candidateUserId))
            || (me.isRecruiter() && applications.existsByCandidateIdAndJobOfferRecruiterId(candidateUserId, me.id()));
        if (!allowed) {
            throw new NotFoundException("Candidate profile not found");
        }
        return CandidateProfileResponse.from(findByUser(candidateUserId));
    }

    private CandidateProfile findByUser(Long userId) {
        return profiles.findByUserId(userId).orElseThrow(() -> new NotFoundException("Candidate profile not found"));
    }

    private static String trim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}