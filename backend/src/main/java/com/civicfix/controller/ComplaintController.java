package com.civicfix.controller;

import com.civicfix.dto.*;
import com.civicfix.model.Comment;
import com.civicfix.model.Complaint;
import com.civicfix.security.SecurityUser;
import com.civicfix.service.ComplaintService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Citizen-facing complaint endpoints. The logged-in user's identity always
 * comes from the SecurityContext (@AuthenticationPrincipal) — never from
 * request parameters, so citizens cannot act on other people's complaints.
 */
@RestController
@RequestMapping("/api/complaints")
public class ComplaintController {

    private final ComplaintService complaintService;

    public ComplaintController(ComplaintService complaintService) {
        this.complaintService = complaintService;
    }

    /** Submit a new complaint (multipart: fields + optional image). */
    @PostMapping(consumes = "multipart/form-data")
    public ResponseEntity<ComplaintResponse> create(
            @AuthenticationPrincipal SecurityUser principal,
            @Valid @ModelAttribute ComplaintRequest request,
            @RequestParam(value = "image", required = false) MultipartFile image) {
        Complaint created = complaintService.create(principal.getUser(), request, image);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ComplaintResponse.from(created, null));
    }

    /** The citizen's own complaints, with filters + pagination. */
    @GetMapping("/my")
    public ResponseEntity<PageResponse<ComplaintResponse>> myComplaints(
            @AuthenticationPrincipal SecurityUser principal,
            @ModelAttribute ComplaintFilter filter) {
        return ResponseEntity.ok(complaintService.getMyComplaints(principal.getUser(), filter));
    }

    /** Per-citizen dashboard counters (real DB counts). */
    @GetMapping("/my/stats")
    public ResponseEntity<Map<String, Long>> myStats(
            @AuthenticationPrincipal SecurityUser principal) {
        return ResponseEntity.ok(complaintService.getMyStats(principal.getUser()));
    }

    /** Complaint detail — authorized per role inside the service. */
    @GetMapping("/{id}")
    public ResponseEntity<ComplaintResponse> getById(
            @AuthenticationPrincipal SecurityUser principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(complaintService.getComplaintDetail(principal.getUser(), id));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<HistoryResponse>> history(
            @AuthenticationPrincipal SecurityUser principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(complaintService.getHistory(principal.getUser(), id));
    }

    @GetMapping("/{id}/comments")
    public ResponseEntity<List<CommentResponse>> comments(
            @AuthenticationPrincipal SecurityUser principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(complaintService.getComments(principal.getUser(), id));
    }

    @PostMapping("/{id}/comments")
    public ResponseEntity<CommentResponse> addComment(
            @AuthenticationPrincipal SecurityUser principal,
            @PathVariable Long id,
            @Valid @RequestBody CommentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(complaintService.addComment(principal.getUser(), id, request.getMessage()));
    }

    /** Citizen confirms the problem is actually fixed. */
    @PostMapping("/{id}/confirm")
    public ResponseEntity<ComplaintResponse> confirm(
            @AuthenticationPrincipal SecurityUser principal,
            @PathVariable Long id) {
        Complaint c = complaintService.confirmResolution(principal.getUser(), id);
        return ResponseEntity.ok(ComplaintResponse.from(c, null));
    }

    /** Citizen reopens a resolved complaint that is still broken. */
    @PostMapping("/{id}/reopen")
    public ResponseEntity<ComplaintResponse> reopen(
            @AuthenticationPrincipal SecurityUser principal,
            @PathVariable Long id,
            @RequestBody(required = false) ReopenRequest request) {
        String reason = request != null ? request.getReason() : null;
        Complaint c = complaintService.reopenComplaint(principal.getUser(), id, reason);
        return ResponseEntity.ok(ComplaintResponse.from(c, null));
    }
}
