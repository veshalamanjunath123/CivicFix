package com.civicfix.config;

import com.civicfix.dto.ApiError;
import com.civicfix.security.ActiveAccountFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final ObjectMapper objectMapper;
    private final ActiveAccountFilter activeAccountFilter;
    private final List<String> allowedOrigins;
    private final String csrfCookieSameSite;

    public SecurityConfig(ObjectMapper objectMapper, ActiveAccountFilter activeAccountFilter,
                          @Value("${app.cors.allowed.origins:http://localhost:5173,http://localhost:3000,http://localhost:3001}")
                          List<String> allowedOrigins,
                          @Value("${app.csrf.cookie.samesite:Lax}") String csrfCookieSameSite) {
        // Spring Boot's auto-configured mapper already has the JavaTimeModule
        // registered, so LocalDateTime fields serialize correctly.
        this.objectMapper = objectMapper;
        this.activeAccountFilter = activeAccountFilter;
        this.allowedOrigins = allowedOrigins;
        this.csrfCookieSameSite = csrfCookieSameSite;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    /**
     * The repository Spring Security uses to persist the SecurityContext
     * (who is logged in) into the HTTP session. Exposed as a bean so the
     * login controller can save the context explicitly.
     */
    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    private CookieCsrfTokenRepository csrfCookieRepository() {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookiePath("/");
        repository.setCookieCustomizer(cookie -> {
            cookie.sameSite(csrfCookieSameSite);
            // Browsers drop SameSite=None cookies that are not Secure.
            if ("None".equalsIgnoreCase(csrfCookieSameSite)) cookie.secure(true);
        });
        return repository;
    }

    private CsrfTokenRequestAttributeHandler csrfRequestHandler() {
        CsrfTokenRequestAttributeHandler handler = new CsrfTokenRequestAttributeHandler();
        // Load the token on every request, so a first-time visitor has the cookie before signing up.
        handler.setCsrfRequestAttributeName(null);
        return handler;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true); // required so the browser sends the session cookie
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            // CSRF protection is ON. The token is stored in a readable cookie
            // (XSRF-TOKEN); the React app sends it back in the X-XSRF-TOKEN header.
            // cookiePath "/" is REQUIRED: without it the browser scopes the
            // cookie to the request's directory (e.g. /api/auth) and it would
            // never be sent to /api/complaints etc.
            .csrf(csrf -> csrf.csrfTokenRepository(csrfCookieRepository())
                // The React app sends the raw cookie value back; the default handler expects a masked one.
                .csrfTokenRequestHandler(csrfRequestHandler()))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/register", "/api/auth/login", "/api/auth/logout").permitAll()
                // NOTE: /uploads/** is intentionally NOT public — files are only
                // served through /api/attachments/{id}/download with authorization.
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/staff/**").hasRole("STAFF")
                .requestMatchers(HttpMethod.GET, "/api/complaints/public/**").permitAll()
                .requestMatchers("/api/complaints/**").authenticated()
                .anyRequest().authenticated()
            )
            .logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .logoutSuccessHandler((request, response, authentication) -> {
                    // Logout clears the CSRF cookie; issue a new one so the next login works.
                    CookieCsrfTokenRepository tokens = csrfCookieRepository();
                    tokens.saveToken(tokens.generateToken(request), request, response);
                    response.setStatus(HttpServletResponse.SC_OK);
                })
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) ->
                    writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required"))
                .accessDeniedHandler((request, response, accessDeniedException) ->
                    writeJsonError(response, HttpServletResponse.SC_FORBIDDEN, "Access denied"))
            )
            // Runs right after the SecurityContext is loaded from the session,
            // BEFORE authorization — so a deactivated user's very next request
            // is rejected even though their session cookie is still valid.
            .addFilterAfter(activeAccountFilter, SecurityContextHolderFilter.class);

        return http.build();
    }

    private void writeJsonError(HttpServletResponse response, int status, String message) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), new ApiError(status, message));
    }
}
