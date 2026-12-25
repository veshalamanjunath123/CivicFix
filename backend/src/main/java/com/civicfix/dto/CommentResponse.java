package com.civicfix.dto;

import com.civicfix.model.Comment;

import java.time.LocalDateTime;

public class CommentResponse {

    private Long id;
    private Long complaintId;
    private Long authorId;
    private String authorName;
    private String authorRole;
    private String message;
    private LocalDateTime createdAt;

    public CommentResponse() {}

    public static CommentResponse from(Comment c) {
        CommentResponse r = new CommentResponse();
        r.id = c.getId();
        r.complaintId = c.getComplaintId();
        r.authorId = c.getAuthorId();
        r.authorName = c.getAuthorName();
        r.authorRole = c.getAuthorRole();
        r.message = c.getMessage();
        r.createdAt = c.getCreatedAt();
        return r;
    }

    public Long getId() { return id; }
    public Long getComplaintId() { return complaintId; }
    public Long getAuthorId() { return authorId; }
    public String getAuthorName() { return authorName; }
    public String getAuthorRole() { return authorRole; }
    public String getMessage() { return message; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
