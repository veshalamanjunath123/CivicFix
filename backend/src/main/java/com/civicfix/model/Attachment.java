package com.civicfix.model;

import java.time.LocalDateTime;

/** Metadata for an uploaded file. The binary content lives on the filesystem,
 *  never in MySQL — this row only stores the generated file name and type. */
public class Attachment {

    private Long id;
    private Long complaintId;
    private String filePath;   // generated UUID file name only, never a full path
    private String fileType;   // REPORT, WORK_START, WORK_COMPLETION, RESOLUTION, OTHER
    private Long uploadedBy;
    private LocalDateTime createdAt;

    public Attachment() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getComplaintId() { return complaintId; }
    public void setComplaintId(Long complaintId) { this.complaintId = complaintId; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }

    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }

    public Long getUploadedBy() { return uploadedBy; }
    public void setUploadedBy(Long uploadedBy) { this.uploadedBy = uploadedBy; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
