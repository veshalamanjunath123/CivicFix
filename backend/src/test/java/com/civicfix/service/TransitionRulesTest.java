package com.civicfix.service;

import com.civicfix.exception.InvalidStatusTransitionException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure unit tests for the workflow rules — no mocks needed because
 * TransitionRules is just logic (no database, no Spring).
 *
 * JUnit 5 basics used here:
 *  - @Test marks a method as a test case.
 *  - assertDoesNotThrow / assertThrows verify expected behavior.
 */
class TransitionRulesTest {

    @Test
    void adminCanReviewSubmittedComplaint() {
        assertDoesNotThrow(() ->
                TransitionRules.assertAllowed("ADMIN", "SUBMITTED", "UNDER_REVIEW"));
    }

    @Test
    void adminCannotSkipWorkflow() {
        // SUBMITTED -> RESOLVED skips review/verify/assign — must be rejected.
        assertThrows(InvalidStatusTransitionException.class, () ->
                TransitionRules.assertAllowed("ADMIN", "SUBMITTED", "RESOLVED"));
    }

    @Test
    void staffCanOnlyStartAssignedWork() {
        assertDoesNotThrow(() ->
                TransitionRules.assertAllowed("STAFF", "ASSIGNED", "IN_PROGRESS"));
        assertThrows(InvalidStatusTransitionException.class, () ->
                TransitionRules.assertAllowed("STAFF", "SUBMITTED", "IN_PROGRESS"));
    }

    @Test
    void citizenCanOnlyConfirmOrReopenResolved() {
        assertDoesNotThrow(() ->
                TransitionRules.assertAllowed("CITIZEN", "RESOLVED", "CITIZEN_CONFIRMED"));
        assertDoesNotThrow(() ->
                TransitionRules.assertAllowed("CITIZEN", "RESOLVED", "REOPENED"));
        // A citizen must never be able to assign or resolve directly.
        assertThrows(InvalidStatusTransitionException.class, () ->
                TransitionRules.assertAllowed("CITIZEN", "RESOLVED", "ASSIGNED"));
    }

    @Test
    void terminalStatesHaveNoTransitions() {
        // REJECTED and CITIZEN_CONFIRMED are not keys in any transition map,
        // so every attempted transition from them is rejected.
        assertThrows(InvalidStatusTransitionException.class, () ->
                TransitionRules.assertAllowed("ADMIN", "REJECTED", "SUBMITTED"));
        assertThrows(InvalidStatusTransitionException.class, () ->
                TransitionRules.assertAllowed("ADMIN", "CITIZEN_CONFIRMED", "IN_PROGRESS"));
        assertTrue(TransitionRules.isTerminal("REJECTED"));
        assertTrue(TransitionRules.isTerminal("CITIZEN_CONFIRMED"));
        assertFalse(TransitionRules.isTerminal("IN_PROGRESS"));
    }
}
