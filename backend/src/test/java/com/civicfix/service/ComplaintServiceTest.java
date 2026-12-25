package com.civicfix.service;

import com.civicfix.dto.ComplaintRequest;
import com.civicfix.dto.ComplaintResponse;
import com.civicfix.exception.InvalidStatusTransitionException;
import com.civicfix.exception.ResourceNotFoundException;
import com.civicfix.model.Complaint;
import com.civicfix.model.User;
import com.civicfix.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ComplaintService — the citizen-facing complaint logic.
 *
 * Mockito concepts used:
 *  - @Mock creates a fake repository. No real database is touched.
 *  - when(...).thenReturn(...) tells the mock what to answer for a call.
 *  - verify(...) checks that a method WAS (or was NOT) called — this is how
 *    we prove side effects like "history was written" happened.
 *  - ArgumentCaptor captures the actual object passed to a method so we can
 *    assert on its fields.
 */
@ExtendWith(MockitoExtension.class)
class ComplaintServiceTest {

    @Mock private ComplaintRepository complaintRepository;
    @Mock private ComplaintHistoryRepository historyRepository;
    @Mock private ComplaintCommentRepository commentRepository;
    @Mock private ComplaintAttachmentRepository attachmentRepository;
    @Mock private StaffAssignmentRepository assignmentRepository;
    @Mock private FileStorageService fileStorageService;

    private ComplaintService service;

    @BeforeEach
    void setUp() {
        // Constructor injection — same wiring Spring does in production.
        service = new ComplaintService(complaintRepository, historyRepository,
                commentRepository, attachmentRepository, assignmentRepository,
                fileStorageService);
    }

    // ---------- helpers ----------

    private User user(Long id, String role) {
        User u = new User();
        u.setId(id);
        u.setName("Test User");
        u.setEmail("user" + id + "@test.com");
        u.setRole(role);
        return u;
    }

    private Complaint complaint(Long id, Long citizenId, String status) {
        Complaint c = new Complaint();
        c.setId(id);
        c.setComplaintCode("CF-2026-" + String.format("%06d", id));
        c.setCitizenId(citizenId);
        c.setCategory("Pothole");
        c.setDescription("Big pothole");
        c.setLocation("MG Road");
        c.setStatus(status);
        return c;
    }

    private ComplaintRequest request() {
        ComplaintRequest r = new ComplaintRequest();
        r.setCategory("Pothole");
        r.setDescription("Big pothole on MG Road");
        r.setLocation("MG Road, Bangalore");
        return r;
    }

    // ---------- creation ----------

    @Test
    void createAssignsCitizenFromLoggedInUserNotRequest() {
        User citizen = user(1L, "CITIZEN");
        when(complaintRepository.save(any(Complaint.class))).thenAnswer(inv -> {
            Complaint c = inv.getArgument(0);
            c.setId(10L);
            return c;
        });

        Complaint created = service.create(citizen, request(), null);

        // citizenId must come from the authenticated user (id=1),
        // and status must start at SUBMITTED.
        assertEquals(1L, created.getCitizenId());
        assertEquals("SUBMITTED", created.getStatus());
        // Friendly code CF-YYYY-XXXXXX must be generated after insert.
        assertTrue(created.getComplaintCode().startsWith("CF-"));
        verify(complaintRepository).updateComplaintCode(eq(10L), startsWith("CF-"));
        // The initial history row (NULL -> SUBMITTED) must be written.
        verify(historyRepository).insert(eq(10L), eq(1L), isNull(),
                eq("SUBMITTED"), anyString());
    }

    // ---------- ownership / access ----------

    @Test
    void citizenCannotViewAnotherCitizensComplaint() {
        Complaint c = complaint(5L, 1L, "SUBMITTED"); // owned by user 1
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));

        User otherCitizen = user(2L, "CITIZEN");
        assertThrows(AccessDeniedException.class,
                () -> service.getComplaintDetail(otherCitizen, 5L));
    }

    @Test
    void ownerCanViewOwnComplaint() {
        Complaint c = complaint(5L, 1L, "SUBMITTED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));
        when(attachmentRepository.findByComplaintId(5L)).thenReturn(java.util.List.of());

        ComplaintResponse resp = service.getComplaintDetail(user(1L, "CITIZEN"), 5L);

        assertEquals(5L, resp.getId());
        assertEquals("CF-2026-000005", resp.getComplaintCode());
    }

    @Test
    void adminCanViewAnyComplaint() {
        Complaint c = complaint(5L, 1L, "SUBMITTED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));
        when(attachmentRepository.findByComplaintId(5L)).thenReturn(java.util.List.of());

        ComplaintResponse resp = service.getComplaintDetail(user(99L, "ADMIN"), 5L);
        assertEquals(5L, resp.getId());
    }

    @Test
    void staffCannotViewUnassignedComplaint() {
        Complaint c = complaint(5L, 1L, "ASSIGNED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));
        when(assignmentRepository.existsForStaff(5L, 7L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> service.getComplaintDetail(user(7L, "STAFF"), 5L));
    }

    @Test
    void missingComplaintReturnsNotFound() {
        when(complaintRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> service.getComplaintDetail(user(1L, "CITIZEN"), 999L));
    }

    // ---------- citizen confirm / reopen ----------

    @Test
    void citizenConfirmsResolvedComplaint() {
        Complaint c = complaint(5L, 1L, "RESOLVED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));

        service.confirmResolution(user(1L, "CITIZEN"), 5L);

        verify(complaintRepository).updateStatus(5L, "CITIZEN_CONFIRMED");
        verify(historyRepository).insert(eq(5L), eq(1L), eq("RESOLVED"),
                eq("CITIZEN_CONFIRMED"), anyString());
    }

    @Test
    void citizenCannotConfirmUnresolvedComplaint() {
        Complaint c = complaint(5L, 1L, "IN_PROGRESS");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));

        assertThrows(InvalidStatusTransitionException.class,
                () -> service.confirmResolution(user(1L, "CITIZEN"), 5L));
        verify(complaintRepository, never()).updateStatus(anyLong(), anyString());
    }

    @Test
    void citizenReopensResolvedComplaintWithReason() {
        Complaint c = complaint(5L, 1L, "RESOLVED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));

        service.reopenComplaint(user(1L, "CITIZEN"), 5L, "Still leaking water");

        verify(complaintRepository).updateStatus(5L, "REOPENED");
        verify(historyRepository).insert(eq(5L), eq(1L), eq("RESOLVED"),
                eq("REOPENED"), eq("Still leaking water"));
    }

    @Test
    void citizenCannotReopenAnotherUsersComplaint() {
        Complaint c = complaint(5L, 1L, "RESOLVED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));

        assertThrows(AccessDeniedException.class,
                () -> service.reopenComplaint(user(2L, "CITIZEN"), 5L, "not mine"));
    }

    // ---------- comments ----------

    @Test
    void commentRequiresAccessToComplaint() {
        Complaint c = complaint(5L, 1L, "SUBMITTED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));
        when(assignmentRepository.existsForStaff(5L, 7L)).thenReturn(false);

        // Staff not assigned -> cannot even comment.
        assertThrows(AccessDeniedException.class,
                () -> service.addComment(user(7L, "STAFF"), 5L, "hello"));
        verify(commentRepository, never()).save(anyLong(), anyLong(), anyString());
    }

    @Test
    void ownerCanCommentOnOwnComplaint() {
        Complaint c = complaint(5L, 1L, "SUBMITTED");
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));
        when(commentRepository.save(eq(5L), eq(1L), eq("any update?")))
                .thenAnswer(inv -> {
                    com.civicfix.model.Comment cm = new com.civicfix.model.Comment();
                    cm.setId(1L);
                    cm.setComplaintId(5L);
                    cm.setAuthorId(1L);
                    cm.setMessage("any update?");
                    return cm;
                });

        var resp = service.addComment(user(1L, "CITIZEN"), 5L, "any update?");
        assertEquals("any update?", resp.getMessage());
    }
}
