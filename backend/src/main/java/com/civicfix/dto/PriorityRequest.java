package com.civicfix.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class PriorityRequest {

    @NotBlank(message = "priority is required")
    @Pattern(regexp = "LOW|MEDIUM|HIGH|CRITICAL",
             message = "priority must be one of: LOW, MEDIUM, HIGH, CRITICAL")
    private String priority;

    public PriorityRequest() {}

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
}
