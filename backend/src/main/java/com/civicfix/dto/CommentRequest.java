package com.civicfix.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CommentRequest {

    @NotBlank(message = "Comment message is required")
    @Size(max = 1000, message = "Comment must be at most 1000 characters")
    private String message;

    public CommentRequest() {}

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
