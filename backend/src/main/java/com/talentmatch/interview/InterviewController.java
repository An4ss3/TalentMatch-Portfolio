package com.talentmatch.interview;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.talentmatch.common.web.PageResponse;
import com.talentmatch.interview.dto.CompleteInterviewRequest;
import com.talentmatch.interview.dto.InterviewRequest;
import com.talentmatch.interview.dto.InterviewResponse;
import com.talentmatch.security.AuthenticatedUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@Tag(name = "Interviews")
public class InterviewController {

    private final InterviewService service;

    public InterviewController(InterviewService service) {
        this.service = service;
    }

    @PostMapping("/api/applications/{applicationId}/interviews")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Schedule an interview (future slot, no overlap for recruiter or candidate)")
    public InterviewResponse schedule(@PathVariable Long applicationId, @Valid @RequestBody InterviewRequest request,
                                      @AuthenticationPrincipal AuthenticatedUser me) {
        return service.schedule(applicationId, request, me);
    }

    @GetMapping("/api/interviews")
    @Operation(summary = "Interviews in the caller's scope. Sort fields: scheduledAt, status")
    public PageResponse<InterviewResponse> search(
            @RequestParam(required = false) InterviewStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String sort,
            @AuthenticationPrincipal AuthenticatedUser me) {
        return service.search(status, from, to, page, size, sort, me);
    }

    @PutMapping("/api/interviews/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Reschedule a SCHEDULED interview")
    public InterviewResponse reschedule(@PathVariable Long id, @Valid @RequestBody InterviewRequest request,
                                        @AuthenticationPrincipal AuthenticatedUser me) {
        return service.reschedule(id, request, me);
    }

    @PatchMapping("/api/interviews/{id}/complete")
    @PreAuthorize("hasRole('RECRUITER')")
    @Operation(summary = "Complete a past interview with rating (1-5) and feedback")
    public InterviewResponse complete(@PathVariable Long id, @Valid @RequestBody CompleteInterviewRequest request,
                                      @AuthenticationPrincipal AuthenticatedUser me) {
        return service.complete(id, request, me);
    }

    @PatchMapping("/api/interviews/{id}/cancel")
    @PreAuthorize("hasRole('RECRUITER')")
    public InterviewResponse cancel(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser me) {
        return service.cancel(id, me);
    }
}
