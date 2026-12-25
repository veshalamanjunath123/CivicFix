package com.civicfix.dto;

import com.civicfix.model.HistoryEntry;

import java.time.LocalDateTime;

public class HistoryResponse {

    private Long id;
    private Long complaintId;
    private Long changedBy;
    private String changedByName;
    private String fromStatus;
    private String toStatus;
    private String remarks;
    private LocalDateTime createdAt;

    public HistoryResponse() {}

    public static HistoryResponse from(HistoryEntry h) {
        HistoryResponse r = new HistoryResponse();
        r.id = h.getId();
        r.complaintId = h.getComplaintId();
        r.changedBy = h.getChangedBy();
        r.changedByName = h.getChangedByName();
        r.fromStatus = h.getFromStatus();
        r.toStatus = h.getToStatus();
        r.remarks = h.getRemarks();
        r.createdAt = h.getCreatedAt();
        return r;
    }

    public Long getId() { return id; }
    public Long getComplaintId() { return complaintId; }
    public Long getChangedBy() { return changedBy; }
    public String getChangedByName() { return changedByName; }
    public String getFromStatus() { return fromStatus; }
    public String getToStatus() { return toStatus; }
    public String getRemarks() { return remarks; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
