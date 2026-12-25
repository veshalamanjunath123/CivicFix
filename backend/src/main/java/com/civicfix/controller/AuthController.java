package com.civicfix.controller;

import com.civicfix.dto.LoginRequest;
import com.civicfix.dto.RegisterRequest;
import com.civicfix.dto.UserResponse;
import com.civicfix.security.SecurityUser;
import com.civicfix.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;

    public AuthController(AuthService authService, AuthenticationManager authenticationManager,
                          SecurityContextRepository securityContextRepository) {
        this.authService = authService;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    /**
     * Session-based login:
     *  1. AuthenticationManager verifies the credentials (BCrypt check happens
     *     inside Spring Security's DaoAuthenticationProvider).
     *  2. We put the resulting Authentication into a fresh SecurityContext.
     *  3. We create the HTTP session FIRST, then rotate its id
     *     (changeSessionId) to prevent session-fixation attacks.
     *  4. securityContextRepository.saveContext() writes the SecurityContext
     *     into the session under the SPRING_SECURITY_CONTEXT attribute.
     * On every later request, SecurityContextHolderFilter reads it back from
     * the JSESSIONID cookie automatically.
     */
    @PostMapping("/login")
    public ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest request,
                                              HttpServletRequest httpRequest,
                                              HttpServletResponse httpResponse) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        httpRequest.getSession();          // create the session before rotating its id
        httpRequest.changeSessionId();     // session-fixation protection
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        SecurityUser principal = (SecurityUser) authentication.getPrincipal();
        return ResponseEntity.ok(UserResponse.from(principal.getUser()));
    }

    /**
     * Logout is handled by Spring Security's LogoutFilter, which intercepts
     * POST /api/auth/logout before it reaches this controller: it clears the
     * SecurityContext, invalidates the HTTP session and deletes JSESSIONID.
     * No controller method is needed here.
     */

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal SecurityUser principal) {
        // Requires authentication (enforced by SecurityConfig), so principal
        // is never null here; anonymous requests get a 401 from the entry point.
        return ResponseEntity.ok(UserResponse.from(principal.getUser()));
    }
}
