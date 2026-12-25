package com.civicfix.dto;

import jakarta.validation.constraints.Size;

/** Partial update for a department — null fields are left unchanged. */
public class DepartmentUpdateRequest {

    @Size(max = 120, message = "Department name must be at most 120 characters")
    private String name;

    @Size(max = 255, message = "Description must be at most 255 characters")
    private String description;

    public DepartmentUpdateRequest() {}

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
