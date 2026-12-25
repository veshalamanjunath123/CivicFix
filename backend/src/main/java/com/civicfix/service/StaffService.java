package com.civicfix.service;

import com.civicfix.dto.ComplaintResponse;
import com.civicfix.exception.ResourceNotFoundException;
import com.civicfix.model.*;
import com.civicfix.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Staff workflows: view assigned complaints, start work (with photo proof)
 * and complete work (with photo proof + remarks). Every operation verifies
 * the complaint is actually assigned to the logged-in staff member.
 */
@Service
public class StaffService {

    private final ComplaintRepository complaintRepository;
    private final ComplaintHistoryRepository historyRepository;
    private final ComplaintAttachmentRepository attachmentRepository;
    private final StaffAssignmentRepository assignmentRepository;
    private final FileStorageService fileStorageService;

    public StaffService(ComplaintRepository complaintRepository,
                        ComplaintHistoryRepository historyRepository,
                        ComplaintAttachmentRepository attachmentRepository,
                        StaffAssignmentRepository assignmentRepository,
                        FileStorageService fileStorageService) {
        this.complaintRepository = complaintRepository;
        this.historyRepository = historyRepository;
        this.attachmentRepository = attachmentRepository;
        this.assignmentRepository = assignmentRepository;
        this.fileStorageService = fileStorageService;
    }

    /** All complaints assigned to this staff member. */
    public List<ComplaintResponse> getMyAssignments(User staff) {
        return complaintRepository.findByStaffId(staff.getId()).stream()
                .map(c -> ComplaintResponse.from(c, null))
                .collect(Collectors.toList());
    }

    public ComplaintResponse getAssignmentDetail(User staff, Long complaintId) {
        requireAssignment(staff, complaintId);
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found: " + complaintId));
        List<ComplaintResponse.AttachmentResponse> attachments = attachmentRepository
                .findByComplaintId(complaintId).stream()
                .map(ComplaintResponse.AttachmentResponse::from)
                .collect(Collectors.toList());
        return ComplaintResponse.from(complaint, attachments);
    }

    /**
     * Staff starts work: ASSIGNED -> IN_PROGRESS.
     * A WORK_START photo is mandatory (proof-of-work).
     */
    @Transactional
    public Complaint startWork(User staff, Long complaintId, MultipartFile proofPhoto) {
        Complaint complaint = requireAssignmentAndStatus(staff, complaintId,
                ComplaintStatus.IN_PROGRESS.name());

        if (proofPhoto == null || proofPhoto.isEmpty()) {
            throw new IllegalArgumentException("A work-start photo is required");
        }
        String fileName = fileStorageService.save(proofPhoto);
        fileStorageService.deleteOnRollback(fileName);
        attachmentRepository.save(complaintId, fileName, "WORK_START", staff.getId());

        complaintRepository.updateStatus(complaintId, ComplaintStatus.IN_PROGRESS.name());
        historyRepository.insert(complaintId, staff.getId(), complaint.getStatus(),
                ComplaintStatus.IN_PROGRESS.name(), "Work started on site");
        return complaintRepository.findById(complaintId).orElse(complaint);
    }

    /**
     * Staff completes work: IN_PROGRESS -> RESOLVED.
     * A WORK_COMPLETION photo and remarks are mandatory.
     */
    @Transactional
    public Complaint completeWork(User staff, Long complaintId, MultipartFile proofPhoto,
                                  String remarks) {
        Complaint complaint = requireAssignmentAndStatus(staff, complaintId,
                ComplaintStatus.RESOLVED.name());

        if (proofPhoto == null || proofPhoto.isEmpty()) {
            throw new IllegalArgumentException("A work-completion photo is required");
        }
        if (remarks == null || remarks.isBlank()) {
            throw new IllegalArgumentException("Resolution remarks are required");
        }

        String fileName = fileStorageService.save(proofPhoto);
        fileStorageService.deleteOnRollback(fileName);
        attachmentRepository.save(complaintId, fileName, "WORK_COMPLETION", staff.getId());

        complaintRepository.setResolutionRemarks(complaintId, remarks);
        complaintRepository.updateStatus(complaintId, ComplaintStatus.RESOLVED.name());
        historyRepository.insert(complaintId, staff.getId(), complaint.getStatus(),
                ComplaintStatus.RESOLVED.name(), remarks);
        return complaintRepository.findById(complaintId).orElse(complaint);
    }

    // ---------------- guards ----------------

    private void requireAssignment(User staff, Long complaintId) {
        if (!assignmentRepository.existsForStaff(complaintId, staff.getId())) {
            throw new AccessDeniedException("This complaint is not assigned to you");
        }
    }

    private Complaint requireAssignmentAndStatus(User staff, Long complaintId, String targetStatus) {
        requireAssignment(staff, complaintId);
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found: " + complaintId));
        TransitionRules.assertAllowed("STAFF", complaint.getStatus(), targetStatus);
        return complaint;
    }
}
