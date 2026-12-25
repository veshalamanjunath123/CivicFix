package com.civicfix.model;

/**
 * The complaint lifecycle states, stored as strings in MySQL ENUM.
 * The valid transitions between these states are enforced in the service layer.
 */
public enum ComplaintStatus {
    SUBMITTED,
    UNDER_REVIEW,
    VERIFIED,
    ASSIGNED,
    IN_PROGRESS,
    RESOLVED,
    CITIZEN_CONFIRMED,
    REJECTED,
    REOPENED
}
