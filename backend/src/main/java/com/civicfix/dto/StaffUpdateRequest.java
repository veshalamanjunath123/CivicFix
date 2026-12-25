package com.civicfix.dto;

import jakarta.validation.constraints.Size;

/** Partial update for a staff member — null fields left unchanged. */
public class StaffUpdateRequest {

    @Size(max = 120)
    private String name;

    @Size(max = 20)
    private String phone;

    private Long departmentId;

    public StaffUpdateRequest() {}

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
}
