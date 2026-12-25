package com.civicfix.service;

import com.civicfix.dto.*;
import com.civicfix.exception.ResourceNotFoundException;
import com.civicfix.model.*;
import com.civicfix.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Admin-only complaint workflows: review, verify, reject, assign,
 * priority changes, overdue list and dashboard statistics.
 * URL-level security already restricts /api/admin/** to ROLE_ADMIN;
 * the transition rules provide a second layer of enforcement here.
 */
@Service
public class AdminService {

    /** SLA deadline (in days) applied at assignment time, by priority. */
    private static final Map<String, Integer> SLA_DAYS = Map.of(
            "LOW", 14, "MEDIUM", 7, "HIGH", 3, "CRITICAL", 1);

    private static final Set<String> VALID_PRIORITIES =
            Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");

    private final ComplaintRepository complaintRepository;
    private final ComplaintHistoryRepository historyRepository;
    private final StaffAssignmentRepository assignmentRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;

    public AdminService(ComplaintRepository complaintRepository,
                        ComplaintHistoryRepository historyRepository,
                        StaffAssignmentRepository assignmentRepository,
                        DepartmentRepository departmentRepository,
                        UserRepository userRepository) {
        this.complaintRepository = complaintRepository;
        this.historyRepository = historyRepository;
        this.assignmentRepository = assignmentRepository;
        this.departmentRepository = departmentRepository;
        this.userRepository = userRepository;
    }

    // ---------------- Review / verify / reject ----------------

    @Transactional
    public Complaint review(User admin, Long complaintId) {
        return transition(admin, complaintId, ComplaintStatus.UNDER_REVIEW.name(),
                "Moved to UNDER_REVIEW");
    }

    @Transactional
    public Complaint verify(User admin, Long complaintId) {
        return transition(admin, complaintId, ComplaintStatus.VERIFIED.name(),
                "Complaint verified as genuine");
    }

    @Transactional
    public Complaint reject(User admin, Long complaintId, String reason) {
        Complaint complaint = getComplaintOrThrow(complaintId);
        TransitionRules.assertAllowed("ADMIN", complaint.getStatus(),
                ComplaintStatus.REJECTED.name());

        complaintRepository.setResolutionRemarks(complaintId, reason);
        complaintRepository.updateStatus(complaintId, ComplaintStatus.REJECTED.name());
        historyRepository.insert(complaintId, admin.getId(), complaint.getStatus(),
                ComplaintStatus.REJECTED.name(), "Rejected: " + reason);
        return complaintRepository.findById(complaintId).orElse(complaint);
    }

    // ---------------- Assignment ----------------

    /**
     * Assigns a VERIFIED (or REOPENED) complaint to a department and,
     * optionally, a specific staff member. Sets the SLA deadline from the
     * complaint's priority. Everything happens in one transaction.
     */
    @Transactional
    public Complaint assign(User admin, Long complaintId, AssignRequest request) {
        Complaint complaint = getComplaintOrThrow(complaintId);
        TransitionRules.assertAllowed("ADMIN", complaint.getStatus(),
                ComplaintStatus.ASSIGNED.name());

        Department department = departmentRepository.findById(request.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Department not found: " + request.getDepartmentId()));
        if (!department.isActive()) {
            throw new IllegalArgumentException(
                    "Cannot assign complaints to an inactive department: " + department.getName());
        }

        String priority = complaint.getPriority();
        if (request.getPriority() != null && !request.getPriority().isBlank()) {
            priority = request.getPriority().toUpperCase();
            if (!VALID_PRIORITIES.contains(priority)) {
                throw new IllegalArgumentException("Invalid priority: " + priority);
            }
            complaintRepository.setPriority(complaintId, priority);
        }

        if (request.getStaffId() != null) {
            User staff = userRepository.findById(request.getStaffId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Staff user not found: " + request.getStaffId()));
            if (!"STAFF".equals(staff.getRole())) {
                throw new IllegalArgumentException("User " + staff.getEmail() + " is not a staff member");
            }
            if (!staff.isActive()) {
                throw new IllegalArgumentException(
                        "Cannot assign to an inactive staff account: " + staff.getEmail());
            }
            // Staff must belong to the department the complaint is routed to.
            if (staff.getDepartmentId() == null
                    || !staff.getDepartmentId().equals(department.getId())) {
                throw new IllegalArgumentException(
                        "Staff member " + staff.getEmail()
                                + " does not belong to department " + department.getName());
            }
        }

        LocalDateTime slaDueAt = LocalDateTime.now()
                .plusDays(SLA_DAYS.getOrDefault(priority, 7));

        complaintRepository.assignToDepartment(complaintId, department.getId(), slaDueAt);
        complaintRepository.updateStatus(complaintId, ComplaintStatus.ASSIGNED.name());

        String remarks = "Assigned to " + department.getName() +
                (request.getStaffId() != null ? " (staff id " + request.getStaffId() + ")" : "");
        historyRepository.insert(complaintId, admin.getId(), complaint.getStatus(),
                ComplaintStatus.ASSIGNED.name(), remarks);

        if (request.getStaffId() != null) {
            // Replace any previous assignment so the old staff member loses
            // access immediately (staff_assignments holds CURRENT state only;
            // the audit trail lives in complaint_history).
            assignmentRepository.deleteByComplaintId(complaintId);
            assignmentRepository.save(complaintId, request.getStaffId(),
                    department.getId(), admin.getId());
        }

        return complaintRepository.findById(complaintId).orElse(complaint);
    }

    // ---------------- Priority ----------------

    /**
     * Changes a complaint's priority. SLA RULE: if the complaint already has
     * an SLA clock (i.e. it has been assigned — sla_due_at is set), the due
     * date is recalculated from THIS moment using the new priority's SLA
     * window, so priority and deadline never contradict each other.
     * Complaints not yet assigned keep sla_due_at = NULL; their SLA is set
     * normally at assignment time.
     * The priority update, SLA update and history row commit in ONE
     * transaction — a failure anywhere rolls everything back.
     */
    @Transactional
    public Complaint updatePriority(User admin, Long complaintId, String priority) {
        Complaint complaint = getComplaintOrThrow(complaintId);
        if (TransitionRules.isTerminal(complaint.getStatus())) {
            throw new IllegalStateException(
                    "Cannot change priority of a " + complaint.getStatus() + " complaint");
        }
        String normalized = priority.toUpperCase();
        if (!VALID_PRIORITIES.contains(normalized)) {
            throw new IllegalArgumentException("Invalid priority: " + priority);
        }

        if (complaint.getSlaDueAt() != null) {
            // Recompute SLA from now using the NEW priority's window.
            LocalDateTime newSla = LocalDateTime.now()
                    .plusDays(SLA_DAYS.getOrDefault(normalized, 7));
            complaintRepository.updatePriorityAndSla(complaintId, normalized, newSla);
            historyRepository.insert(complaintId, admin.getId(), complaint.getStatus(),
                    complaint.getStatus(),
                    "Priority " + complaint.getPriority() + " -> " + normalized
                            + "; SLA due " + newSla);
        } else {
            complaintRepository.setPriority(complaintId, normalized);
        }
        return complaintRepository.findById(complaintId).orElse(complaint);
    }

    // ---------------- Shared transition helper ----------------

    private Complaint transition(User admin, Long complaintId, String targetStatus, String remarks) {
        Complaint complaint = getComplaintOrThrow(complaintId);
        TransitionRules.assertAllowed("ADMIN", complaint.getStatus(), targetStatus);
        complaintRepository.updateStatus(complaintId, targetStatus);
        historyRepository.insert(complaintId, admin.getId(), complaint.getStatus(),
                targetStatus, remarks);
        return complaintRepository.findById(complaintId).orElse(complaint);
    }

    private Complaint getComplaintOrThrow(Long complaintId) {
        return complaintRepository.findById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found: " + complaintId));
    }

    // ---------------- Queries / stats ----------------

    public List<Department> getDepartments() {
        return departmentRepository.findAll();
    }

    public List<User> getStaffMembers() {
        return userRepository.findByRole("STAFF");
    }

    public List<Complaint> getOverdueComplaints() {
        return complaintRepository.findOverdue();
    }

    public DashboardStats getDashboardStats() {
        DashboardStats stats = new DashboardStats();
        stats.setTotalComplaints(complaintRepository.countAll());
        stats.setByStatus(complaintRepository.countGroupedBy("status"));
        stats.setByCategory(complaintRepository.countGroupedBy("category"));
        stats.setByDepartment(complaintRepository.countGroupedByDepartment());
        stats.setOverdueCount(complaintRepository.countOverdue());
        stats.setResolvedCount(complaintRepository.countResolved());
        stats.setAvgResolutionHours(complaintRepository.avgResolutionHours());
        return stats;
    }
}
