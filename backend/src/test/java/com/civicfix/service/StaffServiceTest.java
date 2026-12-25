package com.civicfix.service;

import com.civicfix.exception.InvalidStatusTransitionException;
import com.civicfix.model.Complaint;
import com.civicfix.model.User;
import com.civicfix.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for StaffService — assignment checks and proof-of-work rules.
 * FileStorageService is mocked so tests never touch the real filesystem.
 */
@ExtendWith(MockitoExtension.class)
class StaffServiceTest {

    @Mock private ComplaintRepository complaintRepository;
    @Mock private ComplaintHistoryRepository historyRepository;
    @Mock private ComplaintAttachmentRepository attachmentRepository;
    @Mock private StaffAssignmentRepository assignmentRepository;
    @Mock private FileStorageService fileStorageService;

    private StaffService service;

    @BeforeEach
    void setUp() {
        service = new StaffService(complaintRepository, historyRepository,
                attachmentRepository, assignmentRepository, fileStorageService);
    }

    private User staff() {
        User u = new User();
        u.setId(7L);
        u.setName("Field Staff");
        u.setEmail("staff@civicfix.app");
        u.setRole("STAFF");
        return u;
    }

    private Complaint complaint(Long id, String status) {
        Complaint c = new Complaint();
        c.setId(id);
        c.setCitizenId(1L);
        c.setStatus(status);
        return c;
    }

    private MockMultipartFile photo() {
        return new MockMultipartFile("proof", "site.jpg", "image/jpeg", new byte[]{1, 2, 3});
    }

    // ---------- start work ----------

    @Test
    void startWorkMovesAssignedToInProgress() {
        Complaint c = complaint(5L, "ASSIGNED");
        when(assignmentRepository.existsForStaff(5L, 7L)).thenReturn(true);
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));
        when(fileStorageService.save(any())).thenReturn("uuid-site.jpg");

        service.startWork(staff(), 5L, photo());

        verify(attachmentRepository).save(eq(5L), eq("uuid-site.jpg"), eq("WORK_START"), eq(7L));
        verify(complaintRepository).updateStatus(5L, "IN_PROGRESS");
        verify(historyRepository).insert(eq(5L), eq(7L), eq("ASSIGNED"),
                eq("IN_PROGRESS"), anyString());
    }

    @Test
    void startWorkRequiresAssignment() {
        when(assignmentRepository.existsForStaff(5L, 7L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> service.startWork(staff(), 5L, photo()));
        verify(complaintRepository, never()).updateStatus(anyLong(), anyString());
    }

    @Test
    void startWorkRequiresPhotoProof() {
        Complaint c = complaint(5L, "ASSIGNED");
        when(assignmentRepository.existsForStaff(5L, 7L)).thenReturn(true);
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));

        MockMultipartFile empty = new MockMultipartFile("proof", "", "image/jpeg", new byte[0]);
        assertThrows(IllegalArgumentException.class,
                () -> service.startWork(staff(), 5L, empty));
        verify(complaintRepository, never()).updateStatus(anyLong(), anyString());
    }

    @Test
    void startWorkRejectsWrongStatus() {
        Complaint c = complaint(5L, "SUBMITTED"); // not assigned yet
        when(assignmentRepository.existsForStaff(5L, 7L)).thenReturn(true);
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));

        assertThrows(InvalidStatusTransitionException.class,
                () -> service.startWork(staff(), 5L, photo()));
    }

    // ---------- complete work ----------

    @Test
    void completeWorkMovesInProgressToResolved() {
        Complaint c = complaint(5L, "IN_PROGRESS");
        when(assignmentRepository.existsForStaff(5L, 7L)).thenReturn(true);
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));
        when(fileStorageService.save(any())).thenReturn("uuid-done.jpg");

        service.completeWork(staff(), 5L, photo(), "Pothole filled and compacted");

        verify(attachmentRepository).save(eq(5L), eq("uuid-done.jpg"), eq("WORK_COMPLETION"), eq(7L));
        verify(complaintRepository).setResolutionRemarks(5L, "Pothole filled and compacted");
        verify(complaintRepository).updateStatus(5L, "RESOLVED");
        verify(historyRepository).insert(eq(5L), eq(7L), eq("IN_PROGRESS"),
                eq("RESOLVED"), eq("Pothole filled and compacted"));
    }

    @Test
    void completeWorkRequiresRemarks() {
        Complaint c = complaint(5L, "IN_PROGRESS");
        when(assignmentRepository.existsForStaff(5L, 7L)).thenReturn(true);
        when(complaintRepository.findById(5L)).thenReturn(Optional.of(c));

        assertThrows(IllegalArgumentException.class,
                () -> service.completeWork(staff(), 5L, photo(), "  "));
        verify(complaintRepository, never()).updateStatus(anyLong(), anyString());
    }

    @Test
    void staffCannotCompleteUnassignedComplaint() {
        when(assignmentRepository.existsForStaff(5L, 7L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> service.completeWork(staff(), 5L, photo(), "done"));
    }
}
