package com.civicfix.dto;

import jakarta.validation.constraints.NotNull;

public class AssignRequest {

    @NotNull(message = "departmentId is required")
    private Long departmentId;

    // Optional: assign a specific staff member immediately.
    private Long staffId;

    // Optional: override the priority at assignment time.
    private String priority;

    public AssignRequest() {}

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public Long getStaffId() { return staffId; }
    public void setStaffId(Long staffId) { this.staffId = staffId; }

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
}
