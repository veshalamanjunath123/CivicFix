package com.civicfix.dto;

import com.civicfix.model.Attachment;
import com.civicfix.model.Complaint;

import java.time.LocalDateTime;
import java.util.List;

/** API representation of a complaint. Never exposes internal file paths —
 *  attachments are referenced by their secure download URL instead. */
public class ComplaintResponse {

    private Long id;
    private String complaintCode;
    private Long citizenId;
    private String citizenName;
    private String category;
    private String description;
    private String location;
    private String priority;
    private String status;
    private Long departmentId;
    private String departmentName;
    private LocalDateTime slaDueAt;
    private String resolutionRemarks;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<AttachmentResponse> attachments;

    public ComplaintResponse() {}

    public static ComplaintResponse from(Complaint c, List<AttachmentResponse> attachments) {
        ComplaintResponse r = new ComplaintResponse();
        r.id = c.getId();
        r.complaintCode = c.getComplaintCode();
        r.citizenId = c.getCitizenId();
        r.citizenName = c.getCitizenName();
        r.category = c.getCategory();
        r.description = c.getDescription();
        r.location = c.getLocation();
        r.priority = c.getPriority();
        r.status = c.getStatus();
        r.departmentId = c.getDepartmentId();
        r.departmentName = c.getDepartmentName();
        r.slaDueAt = c.getSlaDueAt();
        r.resolutionRemarks = c.getResolutionRemarks();
        r.createdAt = c.getCreatedAt();
        r.updatedAt = c.getUpdatedAt();
        r.attachments = attachments;
        return r;
    }

    public Long getId() { return id; }
    public String getComplaintCode() { return complaintCode; }
    public Long getCitizenId() { return citizenId; }
    public String getCitizenName() { return citizenName; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }
    public String getPriority() { return priority; }
    public String getStatus() { return status; }
    public Long getDepartmentId() { return departmentId; }
    public String getDepartmentName() { return departmentName; }
    public LocalDateTime getSlaDueAt() { return slaDueAt; }
    public String getResolutionRemarks() { return resolutionRemarks; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public List<AttachmentResponse> getAttachments() { return attachments; }

    /** Lightweight attachment view — exposes a download URL, not a path. */
    public static class AttachmentResponse {
        private Long id;
        private String fileType;
        private String url;
        private LocalDateTime createdAt;

        public AttachmentResponse() {}

        public static AttachmentResponse from(Attachment a) {
            AttachmentResponse r = new AttachmentResponse();
            r.id = a.getId();
            r.fileType = a.getFileType();
            r.url = "/api/attachments/" + a.getId() + "/download";
            r.createdAt = a.getCreatedAt();
            return r;
        }

        public Long getId() { return id; }
        public String getFileType() { return fileType; }
        public String getUrl() { return url; }
        public LocalDateTime getCreatedAt() { return createdAt; }
    }
}
