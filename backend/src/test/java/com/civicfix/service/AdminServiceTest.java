package com.civicfix.service;

import com.civicfix.dto.AssignRequest;
import com.civicfix.exception.InvalidStatusTransitionException;
import com.civicfix.exception.ResourceNotFoundException;
import com.civicfix.model.Complaint;
import com.civicfix.model.Department;
import com.civicfix.model.User;
import com.civicfix.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for AdminService — admin review/verify/reject/assign/priority.
 * Again: repositories are mocked; we verify business rules and that the
 * correct repository calls happen (status update + history insert together).
 */
@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock private ComplaintRepository complaintRepository;
    @Mock private ComplaintHistoryRepository historyRepository;
    @Mock private StaffAssignmentRepository assignmentRepository;
    @Mock private DepartmentRepository departmentRepository;
    @Mock private UserRepository userRepository;

    private AdminService service;

    @BeforeEach
    void setUp() {
        service = new AdminService(complaintRepository, historyRepository,
                assignmentRepository, departmentRepository, userRepository);
    }

    private User admin() {
        User u = new User();
        u.setId(99L);
        u.setName("Admin");
        u.setEmail("admin@civicfix.app");
        u.setRole("ADMIN");
        return u;
    }

    private Complaint complaint(Long id, String status) {
        Complaint c = new Complaint();
        c.setId(id);
        c.setCitizenId(1L);
        c.setStatus(status);
        c.setPriority("MEDIUM");
        return c;
    }

    @Test
    void verifyMovesUnderReviewToVerified() {
        Complaint c = complaint(5L, "UNDER_REVIEW");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));

        service.verify(admin(), 5L);

        verify(complaintRepository).updateStatus(5L, "VERIFIED");
        verify(historyRepository).insert(eq(5L), eq(99L), eq("UNDER_REVIEW"),
                eq("VERIFIED"), anyString());
    }

    @Test
    void verifyRejectsInvalidTransition() {
        Complaint c = complaint(5L, "SUBMITTED"); // not UNDER_REVIEW yet
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));

        assertThrows(InvalidStatusTransitionException.class,
                () -> service.verify(admin(), 5L));
        verify(complaintRepository, never()).updateStatus(anyLong(), anyString());
    }

    @Test
    void rejectStoresReasonAndHistory() {
        Complaint c = complaint(5L, "SUBMITTED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));

        service.reject(admin(), 5L, "Duplicate of CF-2026-000001");

        verify(complaintRepository).setResolutionRemarks(5L, "Duplicate of CF-2026-000001");
        verify(complaintRepository).updateStatus(5L, "REJECTED");
        verify(historyRepository).insert(eq(5L), eq(99L), eq("SUBMITTED"),
                eq("REJECTED"), contains("Duplicate"));
    }

    @Test
    void assignSetsDepartmentStaffAndSla() {
        Complaint c = complaint(5L, "VERIFIED");
        c.setPriority("HIGH"); // HIGH -> 3 day SLA
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));
        when(departmentRepository.findById(2L))
                .thenReturn(Optional.of(new Department(2L, "Public Works", null, true, LocalDateTime.now())));
        User staff = new User();
        staff.setId(7L); staff.setRole("STAFF"); staff.setEmail("staff@x.com");
        staff.setDepartmentId(2L); // staff must belong to the assigned department
        when(userRepository.findById(7L)).thenReturn(Optional.of(staff));

        AssignRequest req = new AssignRequest();
        req.setDepartmentId(2L);
        req.setStaffId(7L);

        service.assign(admin(), 5L, req);

        verify(complaintRepository).assignToDepartment(eq(5L), eq(2L), any(LocalDateTime.class));
        verify(complaintRepository).updateStatus(5L, "ASSIGNED");
        // Old assignments must be cleared BEFORE inserting the new one so a
        // previously assigned staff member loses access immediately.
        verify(assignmentRepository).deleteByComplaintId(5L);
        verify(assignmentRepository).save(5L, 7L, 2L, 99L);
        verify(historyRepository).insert(eq(5L), eq(99L), eq("VERIFIED"),
                eq("ASSIGNED"), contains("Public Works"));
    }

    @Test
    void assignFailsForUnknownDepartment() {
        Complaint c = complaint(5L, "VERIFIED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));
        when(departmentRepository.findById(55L)).thenReturn(Optional.empty());

        AssignRequest req = new AssignRequest();
        req.setDepartmentId(55L);

        // Unknown department -> 404 ResourceNotFoundException (not 400).
        assertThrows(ResourceNotFoundException.class, () -> service.assign(admin(), 5L, req));
        verify(complaintRepository, never()).updateStatus(anyLong(), anyString());
    }

    @Test
    void assignRejectsNonStaffUser() {
        Complaint c = complaint(5L, "VERIFIED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));
        when(departmentRepository.findById(2L))
                .thenReturn(Optional.of(new Department(2L, "Public Works", null, true, LocalDateTime.now())));
        User citizen = new User();
        citizen.setId(3L); citizen.setRole("CITIZEN");
        when(userRepository.findById(3L)).thenReturn(Optional.of(citizen));

        AssignRequest req = new AssignRequest();
        req.setDepartmentId(2L);
        req.setStaffId(3L);

        assertThrows(IllegalArgumentException.class, () -> service.assign(admin(), 5L, req));
    }

    @Test
    void priorityChangeBlockedOnTerminalComplaint() {
        Complaint c = complaint(5L, "CITIZEN_CONFIRMED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));

        assertThrows(IllegalStateException.class,
                () -> service.updatePriority(admin(), 5L, "HIGH"));
        verify(complaintRepository, never()).setPriority(anyLong(), anyString());
    }

    @Test
    void assignRejectsInactiveStaff() {
        Complaint c = complaint(5L, "VERIFIED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));
        when(departmentRepository.findById(2L))
                .thenReturn(Optional.of(new Department(2L, "Public Works", null, true, LocalDateTime.now())));
        User staff = new User();
        staff.setId(7L); staff.setRole("STAFF"); staff.setEmail("staff@x.com");
        staff.setDepartmentId(2L); staff.setActive(false); // deactivated account
        when(userRepository.findById(7L)).thenReturn(Optional.of(staff));

        AssignRequest req = new AssignRequest();
        req.setDepartmentId(2L); req.setStaffId(7L);

        assertThrows(IllegalArgumentException.class, () -> service.assign(admin(), 5L, req));
        verify(assignmentRepository, never()).save(anyLong(), anyLong(), anyLong(), anyLong());
    }

    @Test
    void assignRejectsStaffFromDifferentDepartment() {
        Complaint c = complaint(5L, "VERIFIED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));
        when(departmentRepository.findById(2L))
                .thenReturn(Optional.of(new Department(2L, "Public Works", null, true, LocalDateTime.now())));
        User staff = new User();
        staff.setId(7L); staff.setRole("STAFF"); staff.setEmail("staff@x.com");
        staff.setDepartmentId(9L); // belongs to a DIFFERENT department
        when(userRepository.findById(7L)).thenReturn(Optional.of(staff));

        AssignRequest req = new AssignRequest();
        req.setDepartmentId(2L); req.setStaffId(7L);

        assertThrows(IllegalArgumentException.class, () -> service.assign(admin(), 5L, req));
        verify(assignmentRepository, never()).save(anyLong(), anyLong(), anyLong(), anyLong());
    }

    @Test
    void assignRejectsInactiveDepartment() {
        Complaint c = complaint(5L, "VERIFIED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));
        when(departmentRepository.findById(2L))
                .thenReturn(Optional.of(new Department(2L, "Old Dept", null, false, LocalDateTime.now())));

        AssignRequest req = new AssignRequest();
        req.setDepartmentId(2L);

        assertThrows(IllegalArgumentException.class, () -> service.assign(admin(), 5L, req));
        verify(complaintRepository, never()).updateStatus(anyLong(), anyString());
    }

    @Test
    void assignComputesSlaFromPriority() {
        Complaint c = complaint(5L, "VERIFIED");
        c.setPriority("CRITICAL"); // CRITICAL -> 1 day SLA
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));
        when(departmentRepository.findById(2L))
                .thenReturn(Optional.of(new Department(2L, "Public Works", null, true, LocalDateTime.now())));

        AssignRequest req = new AssignRequest();
        req.setDepartmentId(2L); // department-only assignment, no staff

        LocalDateTime before = LocalDateTime.now();
        service.assign(admin(), 5L, req);

        org.mockito.ArgumentCaptor<LocalDateTime> captor =
                org.mockito.ArgumentCaptor.forClass(LocalDateTime.class);
        verify(complaintRepository).assignToDepartment(eq(5L), eq(2L), captor.capture());
        LocalDateTime due = captor.getValue();
        // SLA should be ~1 day from now (allow a few seconds of test execution time)
        assertTrue(due.isAfter(before.plusHours(23)) && due.isBefore(before.plusDays(2)),
                "CRITICAL SLA should be ~1 day, got " + due);
        // Department-only assignment: no staff_assignments row is written.
        verify(assignmentRepository, never()).save(anyLong(), anyLong(), anyLong(), anyLong());
    }

    @Test
    void priorityChangeOnAssignedComplaintRecomputesSla() {
        // Complaint already assigned -> sla_due_at is set -> changing priority
        // must recompute the SLA from NOW using the new priority's window.
        Complaint c = complaint(5L, "ASSIGNED");
        c.setPriority("LOW");                       // old priority: 14-day SLA
        c.setSlaDueAt(LocalDateTime.now().plusDays(14));
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));

        service.updatePriority(admin(), 5L, "CRITICAL"); // new: 1-day SLA

        org.mockito.ArgumentCaptor<LocalDateTime> captor =
                org.mockito.ArgumentCaptor.forClass(LocalDateTime.class);
        verify(complaintRepository).updatePriorityAndSla(eq(5L), eq("CRITICAL"), captor.capture());
        LocalDateTime newSla = captor.getValue();
        // ~1 day from now, definitely NOT the old 14-day deadline.
        assertTrue(newSla.isBefore(LocalDateTime.now().plusDays(2)),
                "CRITICAL SLA should be ~1 day, got " + newSla);
        // The change is audited in complaint_history (same from/to status,
        // remarks explain the priority + SLA change).
        verify(historyRepository).insert(eq(5L), eq(99L), eq("ASSIGNED"), eq("ASSIGNED"),
                contains("CRITICAL"));
        verify(complaintRepository, never()).setPriority(anyLong(), anyString());
    }

    @Test
    void priorityChangeBeforeAssignmentDoesNotSetSla() {
        // Not yet assigned -> sla_due_at is NULL -> only priority changes;
        // SLA will be computed normally at assignment time.
        Complaint c = complaint(5L, "VERIFIED");
        c.setSlaDueAt(null);
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));

        service.updatePriority(admin(), 5L, "HIGH");

        verify(complaintRepository).setPriority(5L, "HIGH");
        verify(complaintRepository, never()).updatePriorityAndSla(anyLong(), anyString(), any());
        verify(historyRepository, never()).insert(anyLong(), anyLong(), anyString(), anyString(), anyString());
    }

    @Test
    void dashboardStatsMapsAllRepositoryValues() {
        when(complaintRepository.countAll()).thenReturn(42L);
        when(complaintRepository.countGroupedBy("status"))
                .thenReturn(java.util.Map.of("SUBMITTED", 10L));
        when(complaintRepository.countGroupedBy("category"))
                .thenReturn(java.util.Map.of("POTHOLE", 5L));
        when(complaintRepository.countGroupedByDepartment())
                .thenReturn(java.util.Map.of("Public Works", 8L));
        when(complaintRepository.countOverdue()).thenReturn(3L);
        when(complaintRepository.countResolved()).thenReturn(20L);
        when(complaintRepository.avgResolutionHours()).thenReturn(36.5);

        var stats = service.getDashboardStats();

        assertEquals(42L, stats.getTotalComplaints());
        assertEquals(3L, stats.getOverdueCount());
        assertEquals(20L, stats.getResolvedCount());
        assertEquals(36.5, stats.getAvgResolutionHours());
        assertEquals(10L, stats.getByStatus().get("SUBMITTED"));
    }

    @Test
    void missingComplaintReturnsNotFound() {
        when(complaintRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.review(admin(), 999L));
    }
}
