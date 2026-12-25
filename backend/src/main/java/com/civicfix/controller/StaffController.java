package com.civicfix.controller;

import com.civicfix.dto.ComplaintResponse;
import com.civicfix.model.Complaint;
import com.civicfix.security.SecurityUser;
import com.civicfix.service.StaffService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Staff endpoints — /api/staff/** requires ROLE_STAFF.
 * The {complaintId} path variable is the ID of the complaint the staff
 * member believes is assigned to them; StaffService verifies the
 * assignment row actually exists before doing anything.
 */
@RestController
@RequestMapping("/api/staff")
public class StaffController {

    private final StaffService staffService;

    public StaffController(StaffService staffService) {
        this.staffService = staffService;
    }

    /** All complaints assigned to the logged-in staff member. */
    @GetMapping("/assignments")
    public ResponseEntity<List<ComplaintResponse>> myAssignments(
            @AuthenticationPrincipal SecurityUser principal) {
        return ResponseEntity.ok(staffService.getMyAssignments(principal.getUser()));
    }

    @GetMapping("/assignments/{complaintId}")
    public ResponseEntity<ComplaintResponse> assignmentDetail(
            @AuthenticationPrincipal SecurityUser principal,
            @PathVariable Long complaintId) {
        return ResponseEntity.ok(staffService.getAssignmentDetail(principal.getUser(), complaintId));
    }

    /** Start work: ASSIGNED -> IN_PROGRESS. Multipart photo proof required. */
    @PostMapping(value = "/assignments/{complaintId}/start", consumes = "multipart/form-data")
    public ResponseEntity<ComplaintResponse> startWork(
            @AuthenticationPrincipal SecurityUser principal,
            @PathVariable Long complaintId,
            @RequestParam("proof") MultipartFile proof) {
        Complaint c = staffService.startWork(principal.getUser(), complaintId, proof);
        return ResponseEntity.ok(ComplaintResponse.from(c, null));
    }

    /** Complete work: IN_PROGRESS -> RESOLVED. Photo proof + remarks required. */
    @PostMapping(value = "/assignments/{complaintId}/complete", consumes = "multipart/form-data")
    public ResponseEntity<ComplaintResponse> completeWork(
            @AuthenticationPrincipal SecurityUser principal,
            @PathVariable Long complaintId,
            @RequestParam("proof") MultipartFile proof,
            @RequestParam("remarks") String remarks) {
        Complaint c = staffService.completeWork(principal.getUser(), complaintId, proof, remarks);
        return ResponseEntity.ok(ComplaintResponse.from(c, null));
    }
}
