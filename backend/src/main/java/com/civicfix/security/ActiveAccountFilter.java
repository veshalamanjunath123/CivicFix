package com.civicfix.security;

import com.civicfix.dto.ApiError;
import com.civicfix.model.User;
import com.civicfix.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Active-account enforcement filter.
 *
 * WHY THIS EXISTS:
 * Spring Security checks UserDetails.isEnabled() only at LOGIN time. Without
 * this filter, a user whose account an admin deactivates could keep using an
 * already-authenticated session until it expired.
 *
 * WHAT IT DOES:
 * For every request that carries an authenticated SecurityUser, it re-reads
 * the user row from the database and verifies is_active is still true.
 * If the account was deactivated (or deleted), the filter:
 *   1. invalidates the HTTP session,
 *   2. clears the SecurityContext,
 *   3. responds 401 — the user must log in again.
 *
 * Reactivation works automatically: once is_active is true again, the same
 * credentials can log in (isEnabled() is checked again at login).
 *
 * PERFORMANCE NOTE: this adds one indexed primary-key lookup per authenticated
 * request. For a portfolio-scale app that is acceptable; a production system
 * might cache the flag briefly or push deactivation events instead.
 */
@Component
public class ActiveAccountFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public ActiveAccountFilter(UserRepository userRepository, ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        // Only enforce for OUR authenticated users. Anonymous requests and
        // non-SecurityUser principals (e.g. test mocks) pass straight through —
        // Spring Security's own authorization rules handle those.
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof SecurityUser securityUser)) {
            filterChain.doFilter(request, response);
            return;
        }

        Long userId = securityUser.getUser().getId();
        Optional<User> fresh = userId == null ? Optional.empty() : userRepository.findById(userId);

        if (fresh.isEmpty() || !fresh.get().isActive()) {
            // Account deactivated or removed: kill the session immediately.
            if (request.getSession(false) != null) {
                request.getSession(false).invalidate();
            }
            SecurityContextHolder.clearContext();
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getWriter(),
                    new ApiError(HttpServletResponse.SC_UNAUTHORIZED,
                            "Account is no longer active. Please log in again."));
            return;
        }

        filterChain.doFilter(request, response);
    }
}
