package com.civicfix.service;

import com.civicfix.dto.*;
import com.civicfix.exception.ResourceNotFoundException;
import com.civicfix.model.*;
import com.civicfix.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Core complaint operations: creation, citizen-owned queries, shared
 * access checks, comments, citizen confirm/reopen and history.
 * Admin-only and staff-only workflows live in AdminService / StaffService.
 */
@Service
public class ComplaintService {

    private final ComplaintRepository complaintRepository;
    private final ComplaintHistoryRepository historyRepository;
    private final ComplaintCommentRepository commentRepository;
    private final ComplaintAttachmentRepository attachmentRepository;
    private final StaffAssignmentRepository assignmentRepository;
    private final FileStorageService fileStorageService;

    public ComplaintService(ComplaintRepository complaintRepository,
                            ComplaintHistoryRepository historyRepository,
                            ComplaintCommentRepository commentRepository,
                            ComplaintAttachmentRepository attachmentRepository,
                            StaffAssignmentRepository assignmentRepository,
                            FileStorageService fileStorageService) {
        this.complaintRepository = complaintRepository;
        this.historyRepository = historyRepository;
        this.commentRepository = commentRepository;
        this.attachmentRepository = attachmentRepository;
        this.assignmentRepository = assignmentRepository;
        this.fileStorageService = fileStorageService;
    }

    // ------------------------------------------------------------------
    // Creation (citizen)
    // ------------------------------------------------------------------

    /**
     * Creates a complaint for the authenticated citizen.
     * The citizen id ALWAYS comes from the logged-in user — never from
     * the request — so nobody can file a complaint on someone else's behalf.
     */
    @Transactional
    public Complaint create(User citizen, ComplaintRequest request, MultipartFile image) {
        Complaint complaint = new Complaint();
        // Placeholder, replaced after insert. Must fit complaint_code VARCHAR(20).
        complaint.setComplaintCode("TMP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        complaint.setCitizenId(citizen.getId());
        complaint.setCategory(request.getCategory());
        complaint.setDescription(request.getDescription());
        complaint.setLocation(request.getLocation());
        complaint.setLatitude(request.getLatitude());
        complaint.setLongitude(request.getLongitude());
        complaint.setStatus(ComplaintStatus.SUBMITTED.name());

        Complaint saved = complaintRepository.save(complaint);

        // Friendly code based on the generated id: CF-2026-000042
        String code = "CF-" + LocalDateTime.now().getYear() + "-" +
                String.format("%06d", saved.getId());
        complaintRepository.updateComplaintCode(saved.getId(), code);
        saved.setComplaintCode(code);

        if (image != null && !image.isEmpty()) {
            String fileName = fileStorageService.save(image);
            // If this transaction rolls back, the file is deleted from disk too.
            fileStorageService.deleteOnRollback(fileName);
            attachmentRepository.save(saved.getId(), fileName, "REPORT", citizen.getId());
        }

        // Audit trail starts here: NULL -> SUBMITTED
        historyRepository.insert(saved.getId(), citizen.getId(), null,
                ComplaintStatus.SUBMITTED.name(), "Complaint submitted");

        return saved;
    }

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    public PageResponse<ComplaintResponse> getMyComplaints(User citizen, ComplaintFilter filter) {
        long total = complaintRepository.count(filter, citizen.getId());
        List<ComplaintResponse> content = complaintRepository
                .search(filter, citizen.getId()).stream()
                .map(c -> ComplaintResponse.from(c, null)) // attachments omitted in lists
                .collect(Collectors.toList());
        return new PageResponse<>(content, filter.getPage(), filter.getSize(), total);
    }

    public PageResponse<ComplaintResponse> getAllComplaints(ComplaintFilter filter) {
        long total = complaintRepository.count(filter, null);
        List<ComplaintResponse> content = complaintRepository
                .search(filter, null).stream()
                .map(c -> ComplaintResponse.from(c, null))
                .collect(Collectors.toList());
        return new PageResponse<>(content, filter.getPage(), filter.getSize(), total);
    }

    /** Citizen dashboard counters — real per-user counts, not global stats. */
    public java.util.Map<String, Long> getMyStats(User citizen) {
        ComplaintFilter all = new ComplaintFilter();
        all.setSize(1);
        // Count by querying each known status for this citizen.
        java.util.Map<String, Long> stats = new java.util.LinkedHashMap<>();
        for (ComplaintStatus s : ComplaintStatus.values()) {
            ComplaintFilter f = new ComplaintFilter();
            f.setStatus(s.name());
            stats.put(s.name(), complaintRepository.count(f, citizen.getId()));
        }
        stats.put("TOTAL", complaintRepository.count(all, citizen.getId()));
        return stats;
    }

    // ------------------------------------------------------------------
    // Access control — the heart of authorization
    // ------------------------------------------------------------------

    /**
     * Loads a complaint and verifies the user may see it:
     *  - ADMIN  -> everything
     *  - CITIZEN -> only complaints they submitted
     *  - STAFF  -> only complaints assigned to them
     * Throws ResourceNotFoundException (404) when missing and
     * AccessDeniedException (403) when the user may not see it.
     */
    public Complaint requireAccess(User user, Long complaintId) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found: " + complaintId));

        switch (user.getRole()) {
            case "ADMIN" -> { return complaint; }
            case "CITIZEN" -> {
                if (!complaint.getCitizenId().equals(user.getId())) {
                    throw new AccessDeniedException("You can only view your own complaints");
                }
                return complaint;
            }
            case "STAFF" -> {
                if (!assignmentRepository.existsForStaff(complaintId, user.getId())) {
                    throw new AccessDeniedException("This complaint is not assigned to you");
                }
                return complaint;
            }
            default -> throw new AccessDeniedException("Unknown role");
        }
    }

    public ComplaintResponse getComplaintDetail(User user, Long complaintId) {
        Complaint complaint = requireAccess(user, complaintId);
        List<ComplaintResponse.AttachmentResponse> attachments = attachmentRepository
                .findByComplaintId(complaintId).stream()
                .map(ComplaintResponse.AttachmentResponse::from)
                .collect(Collectors.toList());
        return ComplaintResponse.from(complaint, attachments);
    }

    // ------------------------------------------------------------------
    // Citizen: confirm / reopen (RESOLVED -> terminal or back to queue)
    // ------------------------------------------------------------------

    @Transactional
    public Complaint confirmResolution(User citizen, Long complaintId) {
        Complaint complaint = requireCitizenOwnership(citizen, complaintId);
        TransitionRules.assertAllowed("CITIZEN", complaint.getStatus(),
                ComplaintStatus.CITIZEN_CONFIRMED.name());

        complaintRepository.updateStatus(complaintId, ComplaintStatus.CITIZEN_CONFIRMED.name());
        historyRepository.insert(complaintId, citizen.getId(), complaint.getStatus(),
                ComplaintStatus.CITIZEN_CONFIRMED.name(), "Citizen confirmed the issue is resolved");
        return complaintRepository.findById(complaintId).orElse(complaint);
    }

    @Transactional
    public Complaint reopenComplaint(User citizen, Long complaintId, String reason) {
        Complaint complaint = requireCitizenOwnership(citizen, complaintId);
        TransitionRules.assertAllowed("CITIZEN", complaint.getStatus(),
                ComplaintStatus.REOPENED.name());

        complaintRepository.updateStatus(complaintId, ComplaintStatus.REOPENED.name());
        historyRepository.insert(complaintId, citizen.getId(), complaint.getStatus(),
                ComplaintStatus.REOPENED.name(),
                reason == null || reason.isBlank() ? "Citizen reported the issue is not resolved" : reason);
        return complaintRepository.findById(complaintId).orElse(complaint);
    }

    private Complaint requireCitizenOwnership(User citizen, Long complaintId) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found: " + complaintId));
        if (!complaint.getCitizenId().equals(citizen.getId())) {
            throw new AccessDeniedException("You can only manage your own complaints");
        }
        return complaint;
    }

    // ------------------------------------------------------------------
    // Comments (any role with access to the complaint)
    // ------------------------------------------------------------------

    @Transactional
    public CommentResponse addComment(User user, Long complaintId, String message) {
        requireAccess(user, complaintId); // authorization first
        Comment saved = commentRepository.save(complaintId, user.getId(), message);
        saved.setAuthorName(user.getName());
        saved.setAuthorRole(user.getRole());
        return CommentResponse.from(saved);
    }

    public List<CommentResponse> getComments(User user, Long complaintId) {
        requireAccess(user, complaintId);
        return commentRepository.findByComplaintId(complaintId).stream()
                .map(CommentResponse::from)
                .collect(Collectors.toList());
    }

    public List<HistoryResponse> getHistory(User user, Long complaintId) {
        requireAccess(user, complaintId);
        return historyRepository.findByComplaintId(complaintId).stream()
                .map(HistoryResponse::from)
                .collect(Collectors.toList());
    }
}
