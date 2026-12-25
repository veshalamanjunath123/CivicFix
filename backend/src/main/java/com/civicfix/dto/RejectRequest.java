package com.civicfix.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class RejectRequest {

    @NotBlank(message = "A reason is required when rejecting a complaint")
    @Size(max = 500)
    private String reason;

    public RejectRequest() {}

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
