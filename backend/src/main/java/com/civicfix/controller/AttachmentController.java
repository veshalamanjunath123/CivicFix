package com.civicfix.controller;

import com.civicfix.exception.ResourceNotFoundException;
import com.civicfix.model.Attachment;
import com.civicfix.repository.ComplaintAttachmentRepository;
import com.civicfix.repository.ComplaintRepository;
import com.civicfix.security.SecurityUser;
import com.civicfix.service.ComplaintService;
import com.civicfix.service.FileStorageService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Secure attachment downloads. Instead of exposing the uploads folder as
 * public static files, every download goes through here so the same
 * role-based access rules as the complaint itself are enforced.
 */
@RestController
@RequestMapping("/api/attachments")
public class AttachmentController {

    private final ComplaintAttachmentRepository attachmentRepository;
    private final ComplaintService complaintService;
    private final FileStorageService fileStorageService;

    public AttachmentController(ComplaintAttachmentRepository attachmentRepository,
                                ComplaintService complaintService,
                                FileStorageService fileStorageService) {
        this.attachmentRepository = attachmentRepository;
        this.complaintService = complaintService;
        this.fileStorageService = fileStorageService;
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@AuthenticationPrincipal SecurityUser principal,
                                             @PathVariable Long id) throws Exception {
        Attachment attachment = attachmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found: " + id));

        // Same authorization as viewing the complaint itself.
        complaintService.requireAccess(principal.getUser(), attachment.getComplaintId());

        Path file = fileStorageService.resolve(attachment.getFilePath());
        if (!Files.exists(file)) {
            throw new ResourceNotFoundException("File is missing on disk");
        }

        String contentType = Files.probeContentType(file);
        if (contentType == null) contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;

        Resource resource = new FileSystemResource(file);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" +
                        attachment.getFilePath() + "\"")
                .body(resource);
    }
}
