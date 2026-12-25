package com.civicfix.service;

import com.civicfix.exception.InvalidStatusTransitionException;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The single source of truth for which status transitions each role may
 * perform. Keeping the rules in one place means the workflow can never
 * drift between controllers or services.
 *
 *   SUBMITTED ──review──▶ UNDER_REVIEW ──verify──▶ VERIFIED ──assign──▶ ASSIGNED
 *       │                     │                                          │
 *       └──reject──▶ REJECTED └──reject──▶ REJECTED            staff start▼
 *                                                              IN_PROGRESS
 *                                                                   │
 *                                              staff complete───────▼
 *                                                                   RESOLVED
 *                                                        ┌──────────────┴───────────┐
 *                                              citizen confirm▼            citizen reopen▼
 *                                                   CITIZEN_CONFIRMED            REOPENED
 *                                                                                        │
 *                                                              admin re-assign───────────▼
 *                                                                                        ASSIGNED
 */
public final class TransitionRules {

    private TransitionRules() {}

    private static final Map<String, Set<String>> ADMIN_TRANSITIONS = Map.of(
            "SUBMITTED",     Set.of("UNDER_REVIEW", "REJECTED"),
            "UNDER_REVIEW",  Set.of("VERIFIED", "REJECTED"),
            "VERIFIED",      Set.of("ASSIGNED"),
            "REOPENED",      Set.of("ASSIGNED")
    );

    private static final Map<String, Set<String>> STAFF_TRANSITIONS = Map.of(
            "ASSIGNED",     Set.of("IN_PROGRESS"),
            "IN_PROGRESS",  Set.of("RESOLVED")
    );

    private static final Map<String, Set<String>> CITIZEN_TRANSITIONS = Map.of(
            "RESOLVED", Set.of("CITIZEN_CONFIRMED", "REOPENED")
    );

    /**
     * Throws InvalidStatusTransitionException (HTTP 409) if the role is not
     * allowed to move a complaint from {@code fromStatus} to {@code toStatus}.
     */
    public static void assertAllowed(String role, String fromStatus, String toStatus) {
        Set<String> allowed = switch (role) {
            case "ADMIN" -> ADMIN_TRANSITIONS.getOrDefault(fromStatus, Set.of());
            case "STAFF" -> STAFF_TRANSITIONS.getOrDefault(fromStatus, Set.of());
            case "CITIZEN" -> CITIZEN_TRANSITIONS.getOrDefault(fromStatus, Set.of());
            default -> Set.of();
        };

        if (!allowed.contains(toStatus)) {
            throw new InvalidStatusTransitionException(
                    "Cannot move complaint from " + fromStatus + " to " + toStatus +
                    " as " + role);
        }
    }

    /** Terminal states — no further transitions are allowed from these. */
    public static boolean isTerminal(String status) {
        return List.of("CITIZEN_CONFIRMED", "REJECTED").contains(status);
    }
}
