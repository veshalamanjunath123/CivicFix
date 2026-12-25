package com.civicfix.dto;

import jakarta.validation.constraints.NotNull;

/** Generic activate/deactivate toggle used for departments and user accounts. */
public class ActiveRequest {

    @NotNull(message = "active flag is required")
    private Boolean active;

    public ActiveRequest() {}

    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
}
