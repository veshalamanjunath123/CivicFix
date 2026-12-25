package com.civicfix.controller;

import com.civicfix.dto.UserResponse;
import com.civicfix.exception.DuplicateResourceException;
import com.civicfix.model.User;
import com.civicfix.repository.UserRepository;
import com.civicfix.security.CustomUserDetailsService;
import com.civicfix.security.SecurityUser;
import com.civicfix.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Slice test: runs the real Spring Security filter chain (session auth,
 * CSRF, role rules, JSON error handlers) against AuthController only.
 * Repositories/services are mocked so no database is needed.
 */
@WebMvcTest(AuthController.class)
// SecurityConfig needs the ActiveAccountFilter bean; @WebMvcTest does not
// component-scan plain @Components, so import it explicitly. Its
// UserRepository dependency is the @MockBean above.
@Import({com.civicfix.config.SecurityConfig.class,
        com.civicfix.security.ActiveAccountFilter.class})
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @MockBean
    private CustomUserDetailsService userDetailsService;

    // ActiveAccountFilter re-reads the user row on EVERY authenticated
    // request, so the repository must be mocked in this slice test.
    @MockBean
    private UserRepository userRepository;

    private static final String CITIZEN_EMAIL = "citizen@civicfix.app";
    private static final String CITIZEN_PASSWORD = "Citizen@123";

    private SecurityUser citizenPrincipal() {
        User user = new User();
        user.setId(3L);
        user.setName("Demo Citizen");
        user.setEmail(CITIZEN_EMAIL);
        user.setPassword(new BCryptPasswordEncoder().encode(CITIZEN_PASSWORD));
        user.setRole("CITIZEN");
        return new SecurityUser(user);
    }

    private void stubCitizenLogin() throws Exception {
        when(userDetailsService.loadUserByUsername(CITIZEN_EMAIL))
                .thenReturn(citizenPrincipal());
        // The deactivation filter looks the user up by ID on each request.
        when(userRepository.findById(3L)).thenReturn(java.util.Optional.of(activeDbUser()));
    }

    /** What the database returns for citizen id=3 — active by default. */
    private User activeDbUser() {
        User u = new User();
        u.setId(3L);
        u.setEmail(CITIZEN_EMAIL);
        u.setRole("CITIZEN");
        u.setActive(true);
        return u;
    }

    // ---------- Registration ----------

    @Test
    void registerReturns201WithUserJson() throws Exception {
        // UserResponse is immutable-ish (no setters) — build via UserResponse.from().
        User u = new User();
        u.setId(9L); u.setName("New User"); u.setEmail("new@x.com"); u.setRole("CITIZEN");
        var userResponse = com.civicfix.dto.UserResponse.from(u);
        when(authService.register(any())).thenReturn(userResponse);

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"New User\",\"email\":\"new@x.com\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("new@x.com"))
                .andExpect(jsonPath("$.role").value("CITIZEN"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void registerValidationFailureReturns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"email\":\"not-an-email\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    void registerDuplicateEmailReturns409() throws Exception {
        when(authService.register(any()))
                .thenThrow(new DuplicateResourceException("An account with this email already exists"));

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Dup\",\"email\":\"dup@x.com\",\"password\":\"password123\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An account with this email already exists"));
    }

    // ---------- Login / session ----------

    @Test
    void loginSuccessCreatesSessionAndReturnsUser() throws Exception {
        stubCitizenLogin();

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + CITIZEN_EMAIL + "\",\"password\":\"" + CITIZEN_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(CITIZEN_EMAIL))
                .andExpect(jsonPath("$.role").value("CITIZEN"))
                .andReturn();

        // A session must have been created and the SecurityContext saved into it.
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        org.junit.jupiter.api.Assertions.assertNotNull(session, "Login must create an HTTP session");
    }

    @Test
    void sessionPersistsAcrossRequests() throws Exception {
        stubCitizenLogin();

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + CITIZEN_EMAIL + "\",\"password\":\"" + CITIZEN_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

        // A separate request carrying only the session must stay authenticated.
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(CITIZEN_EMAIL))
                .andExpect(jsonPath("$.role").value("CITIZEN"));
    }

    @Test
    void loginWithWrongPasswordReturns401() throws Exception {
        stubCitizenLogin();

        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + CITIZEN_EMAIL + "\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginWithoutCsrfTokenIsRejected() throws Exception {
        stubCitizenLogin();

        // POST without .with(csrf()) must be blocked by CSRF protection.
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + CITIZEN_EMAIL + "\",\"password\":\"" + CITIZEN_PASSWORD + "\"}"))
                .andExpect(status().isForbidden());
    }

    // ---------- Current user / authorization ----------

    @Test
    void meWithoutSessionReturns401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void citizenCannotAccessAdminEndpoints() throws Exception {
        mockMvc.perform(get("/api/admin/complaints")
                        .with(SecurityMockMvcRequestPostProcessors.user("citizen@civicfix.app").roles("CITIZEN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffCannotAccessAdminEndpoints() throws Exception {
        mockMvc.perform(get("/api/admin/complaints")
                        .with(SecurityMockMvcRequestPostProcessors.user("staff@civicfix.app").roles("STAFF")))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousCannotAccessComplaints() throws Exception {
        mockMvc.perform(get("/api/complaints"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Logout ----------

    @Test
    void logoutInvalidatesSession() throws Exception {
        stubCitizenLogin();

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + CITIZEN_EMAIL + "\",\"password\":\"" + CITIZEN_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

        // Sanity: authenticated before logout.
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk());

        // Logout via the security filter (POST /api/auth/logout + CSRF).
        mockMvc.perform(post("/api/auth/logout").with(csrf()).session(session))
                .andExpect(status().isOk());

        // Same session must now be anonymous.
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Account deactivation ----------

    @Test
    void deactivatedUserLosesAccessOnNextRequest() throws Exception {
        stubCitizenLogin();

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + CITIZEN_EMAIL + "\",\"password\":\"" + CITIZEN_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

        // Sanity: session works while the account is active.
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk());

        // Admin deactivates the account in the database.
        User inactive = activeDbUser();
        inactive.setActive(false);
        when(userRepository.findById(3L)).thenReturn(java.util.Optional.of(inactive));

        // The VERY NEXT request with the still-valid session cookie must fail —
        // isEnabled() is only checked at login, so ActiveAccountFilter does
        // the per-request check.
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void reactivatedUserCanLogInAgain() throws Exception {
        stubCitizenLogin();

        // Deactivated account cannot even log in (isEnabled() = false).
        User inactivePrincipal = new User();
        inactivePrincipal.setId(3L);
        inactivePrincipal.setEmail(CITIZEN_EMAIL);
        inactivePrincipal.setPassword(new BCryptPasswordEncoder().encode(CITIZEN_PASSWORD));
        inactivePrincipal.setRole("CITIZEN");
        inactivePrincipal.setActive(false);
        when(userDetailsService.loadUserByUsername(CITIZEN_EMAIL))
                .thenReturn(new SecurityUser(inactivePrincipal));

        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + CITIZEN_EMAIL + "\",\"password\":\"" + CITIZEN_PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());

        // Admin reactivates -> login works again.
        stubCitizenLogin();
        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + CITIZEN_EMAIL + "\",\"password\":\"" + CITIZEN_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(CITIZEN_EMAIL));
    }
}
