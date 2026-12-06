package com.talentmatch.application;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.talentmatch.application.dto.ApplicationDetailResponse;
import com.talentmatch.application.dto.ApplicationSummaryResponse;
import com.talentmatch.application.dto.ApplyRequest;
import com.talentmatch.application.dto.StatusChangeRequest;
import com.talentmatch.common.web.PageResponse;
import com.talentmatch.security.AuthenticatedUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/applications")
@Tag(name = "Applications")
public class ApplicationController {

    private final ApplicationService service;

    public ApplicationController(ApplicationService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CANDIDATE')")
    @Operation(summary = "Apply to a published offer before its deadline (one application per offer)")
    public ApplicationDetailResponse apply(@Valid @RequestBody ApplyRequest request,
                                           @AuthenticationPrincipal AuthenticatedUser me) {
        return service.apply(request, me);
    }

    @GetMapping
    @Operation(summary = "Search applications in the caller's scope. Sort fields: submittedAt, updatedAt, status, "
        + "candidateName, jobTitle")
    public PageResponse<ApplicationSummaryResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String sort,
            @AuthenticationPrincipal AuthenticatedUser me) {
        return service.search(q, status, jobId, from, to, page, size, sort, me);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Application with status history and interviews")
    public ApplicationDetailResponse get(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser me) {
        return service.get(id, me);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('RECRUITER', 'CANDIDATE')")
    @Operation(summary = "Recruiter: IN_REVIEW, ACCEPTED, REJECTED (comment required). Candidate: WITHDRAWN")
    public ApplicationDetailResponse changeStatus(@PathVariable Long id, @Valid @RequestBody StatusChangeRequest request,
                                                  @AuthenticationPrincipal AuthenticatedUser me) {
        return service.changeStatus(id, request.status(), request.comment(), me);
    }
}
