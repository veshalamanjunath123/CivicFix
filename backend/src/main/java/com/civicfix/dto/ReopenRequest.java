package com.civicfix.dto;

import jakarta.validation.constraints.Size;

public class ReopenRequest {

    @Size(max = 500)
    private String reason;

    public ReopenRequest() {}

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
