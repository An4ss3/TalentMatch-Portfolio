package com.talentmatch.job;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.talentmatch.common.web.PageResponse;
import com.talentmatch.job.dto.JobOfferRequest;
import com.talentmatch.job.dto.JobOfferResponse;
import com.talentmatch.job.dto.JobStatusRequest;
import com.talentmatch.security.AuthenticatedUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/jobs")
@Tag(name = "Job offers")
public class JobOfferController {

    private final JobOfferService service;

    public JobOfferController(JobOfferService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Search offers (admin: all, recruiter: own, candidate: published). "
        + "Sort fields: title, reference, location, deadline, publishedAt, createdAt, status, salaryMax")
    public PageResponse<JobOfferResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) JobStatus status,
            @RequestParam(required = false) ContractType contractType,
            @RequestParam(required = false) WorkMode workMode,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String sort,
            @AuthenticationPrincipal AuthenticatedUser me) {
        return service.search(q, status, contractType, workMode, location, from, to, page, size, sort, me);
    }

    @GetMapping("/{id}")
    public JobOfferResponse get(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser me) {
        return service.get(id, me);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Create a DRAFT offer")
    public JobOfferResponse create(@Valid @RequestBody JobOfferRequest request, @AuthenticationPrincipal AuthenticatedUser me) {
        return service.create(request, me);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    public JobOfferResponse update(@PathVariable Long id, @Valid @RequestBody JobOfferRequest request,
                                   @AuthenticationPrincipal AuthenticatedUser me) {
        return service.update(id, request, me);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @Operation(summary = "Publish (owner) or close (owner or admin) an offer")
    public JobOfferResponse changeStatus(@PathVariable Long id, @Valid @RequestBody JobStatusRequest request,
                                         @AuthenticationPrincipal AuthenticatedUser me) {
        return service.changeStatus(id, request.status(), me);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Delete an offer without applications (otherwise 409: close it instead)")
    public void delete(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser me) {
        service.delete(id, me);
    }
}