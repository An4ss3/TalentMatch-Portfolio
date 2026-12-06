package com.talentmatch.candidate;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.talentmatch.candidate.dto.CandidateProfileRequest;
import com.talentmatch.candidate.dto.CandidateProfileResponse;
import com.talentmatch.security.AuthenticatedUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@Tag(name = "Candidate profiles")
public class CandidateProfileController {

    private final CandidateProfileService service;

    public CandidateProfileController(CandidateProfileService service) {
        this.service = service;
    }

    @GetMapping("/api/me/candidate-profile")
    @PreAuthorize("hasRole('CANDIDATE')")
    public CandidateProfileResponse getMine(@AuthenticationPrincipal AuthenticatedUser me) {
        return service.getMine(me);
    }

    @PutMapping("/api/me/candidate-profile")
    @PreAuthorize("hasRole('CANDIDATE')")
    public CandidateProfileResponse updateMine(@AuthenticationPrincipal AuthenticatedUser me,
                                               @Valid @RequestBody CandidateProfileRequest request) {
        return service.updateMine(me, request);
    }

    @GetMapping("/api/candidates/{userId}/profile")
    @Operation(summary = "View a candidate profile (admin; recruiter if the candidate applied to one of their offers; own)")
    public CandidateProfileResponse get(@PathVariable Long userId, @AuthenticationPrincipal AuthenticatedUser me) {
        return service.get(userId, me);
    }
}