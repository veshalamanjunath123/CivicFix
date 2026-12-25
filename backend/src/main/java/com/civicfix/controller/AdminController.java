package com.civicfix.controller;

import com.civicfix.dto.*;
import com.civicfix.model.Complaint;
import com.civicfix.model.Department;
import com.civicfix.model.User;
import com.civicfix.security.SecurityUser;
import com.civicfix.service.AdminService;
import com.civicfix.service.AdminUserService;
import com.civicfix.service.ComplaintService;
import com.civicfix.service.DepartmentService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Admin endpoints — every route under /api/admin/** requires ROLE_ADMIN
 * (enforced by SecurityConfig before the request even reaches this class).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final ComplaintService complaintService;
    private final DepartmentService departmentService;
    private final AdminUserService adminUserService;

    public AdminController(AdminService adminService, ComplaintService complaintService,
                           DepartmentService departmentService, AdminUserService adminUserService) {
        this.adminService = adminService;
        this.complaintService = complaintService;
        this.departmentService = departmentService;
        this.adminUserService = adminUserService;
    }

    // ---------------- Complaint management ----------------

    @GetMapping("/complaints")
    public ResponseEntity<PageResponse<ComplaintResponse>> allComplaints(
            @ModelAttribute ComplaintFilter filter) {
        return ResponseEntity.ok(complaintService.getAllComplaints(filter));
    }

    @GetMapping("/complaints/overdue")
    public ResponseEntity<List<ComplaintResponse>> overdue() {
        return ResponseEntity.ok(adminService.getOverdueComplaints().stream()
                .map(c -> ComplaintResponse.from(c, null))
                .toList());
    }

    @PostMapping("/complaints/{id}/review")
    public ResponseEntity<ComplaintResponse> review(
            @AuthenticationPrincipal SecurityUser principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(toResponse(adminService.review(principal.getUser(), id)));
    }

    @PostMapping("/complaints/{id}/verify")
    public ResponseEntity<ComplaintResponse> verify(
            @AuthenticationPrincipal SecurityUser principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(toResponse(adminService.verify(principal.getUser(), id)));
    }

    @PostMapping("/complaints/{id}/reject")
    public ResponseEntity<ComplaintResponse> reject(
            @AuthenticationPrincipal SecurityUser principal,
            @PathVariable Long id,
            @Valid @RequestBody RejectRequest request) {
        return ResponseEntity.ok(toResponse(adminService.reject(principal.getUser(), id, request.getReason())));
    }

    @PostMapping("/complaints/{id}/assign")
    public ResponseEntity<ComplaintResponse> assign(
            @AuthenticationPrincipal SecurityUser principal,
            @PathVariable Long id,
            @Valid @RequestBody AssignRequest request) {
        return ResponseEntity.ok(toResponse(adminService.assign(principal.getUser(), id, request)));
    }

    @PatchMapping("/complaints/{id}/priority")
    public ResponseEntity<ComplaintResponse> updatePriority(
            @AuthenticationPrincipal SecurityUser principal,
            @PathVariable Long id,
            @Valid @RequestBody PriorityRequest request) {
        return ResponseEntity.ok(toResponse(
                adminService.updatePriority(principal.getUser(), id, request.getPriority())));
    }

    // ---------------- Department management ----------------

    @GetMapping("/departments")
    public ResponseEntity<List<Department>> departments() {
        return ResponseEntity.ok(departmentService.listAll());
    }

    @GetMapping("/departments/{id}")
    public ResponseEntity<Department> department(@PathVariable Long id) {
        return ResponseEntity.ok(departmentService.getById(id));
    }

    @PostMapping("/departments")
    public ResponseEntity<Department> createDepartment(
            @Valid @RequestBody DepartmentRequest request) {
        return ResponseEntity.status(201).body(departmentService.create(request));
    }

    @PutMapping("/departments/{id}")
    public ResponseEntity<Department> updateDepartment(
            @PathVariable Long id,
            @Valid @RequestBody DepartmentUpdateRequest request) {
        return ResponseEntity.ok(departmentService.update(id, request));
    }

    @PatchMapping("/departments/{id}/active")
    public ResponseEntity<Department> setDepartmentActive(
            @PathVariable Long id,
            @Valid @RequestBody ActiveRequest request) {
        return ResponseEntity.ok(departmentService.setActive(id, request.getActive()));
    }

    // ---------------- Staff management ----------------
    // All responses use UserResponse, which has NO password field —
    // hashes can never leak to the client.

    @GetMapping("/staff")
    public ResponseEntity<List<UserResponse>> staff() {
        return ResponseEntity.ok(adminUserService.listStaff());
    }

    @GetMapping("/staff/{id}")
    public ResponseEntity<UserResponse> staffMember(@PathVariable Long id) {
        return ResponseEntity.ok(adminUserService.getStaff(id));
    }

    @PostMapping("/staff")
    public ResponseEntity<UserResponse> createStaff(
            @Valid @RequestBody StaffRequest request) {
        return ResponseEntity.status(201).body(adminUserService.createStaff(request));
    }

    @PutMapping("/staff/{id}")
    public ResponseEntity<UserResponse> updateStaff(
            @PathVariable Long id,
            @Valid @RequestBody StaffUpdateRequest request) {
        return ResponseEntity.ok(adminUserService.updateStaff(id, request));
    }

    @PatchMapping("/staff/{id}/active")
    public ResponseEntity<UserResponse> setStaffActive(
            @PathVariable Long id,
            @Valid @RequestBody ActiveRequest request) {
        return ResponseEntity.ok(adminUserService.setStaffActive(id, request.getActive()));
    }

    @GetMapping("/staff/workload")
    public ResponseEntity<List<StaffWorkload>> staffWorkload() {
        return ResponseEntity.ok(adminUserService.staffWorkload());
    }

    @GetMapping("/staff/{id}/workload")
    public ResponseEntity<List<StaffWorkload>> staffWorkloadFor(@PathVariable Long id) {
        return ResponseEntity.ok(adminUserService.staffWorkloadFor(id));
    }

    // ---------------- Citizen accounts ----------------

    @GetMapping("/citizens")
    public ResponseEntity<List<UserResponse>> citizens() {
        return ResponseEntity.ok(adminUserService.listCitizens());
    }

    @GetMapping("/citizens/{id}")
    public ResponseEntity<UserResponse> citizen(@PathVariable Long id) {
        return ResponseEntity.ok(adminUserService.getCitizen(id));
    }

    @PatchMapping("/citizens/{id}/active")
    public ResponseEntity<UserResponse> setCitizenActive(
            @PathVariable Long id,
            @Valid @RequestBody ActiveRequest request) {
        return ResponseEntity.ok(adminUserService.setCitizenActive(id, request.getActive()));
    }

    // ---------------- Dashboard ----------------

    @GetMapping("/dashboard/stats")
    public ResponseEntity<DashboardStats> stats() {
        return ResponseEntity.ok(adminService.getDashboardStats());
    }

    private ComplaintResponse toResponse(Complaint c) {
        return ComplaintResponse.from(c, null);
    }
}
