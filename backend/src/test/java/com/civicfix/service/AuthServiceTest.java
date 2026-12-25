package com.civicfix.service;

import com.civicfix.dto.RegisterRequest;
import com.civicfix.dto.UserResponse;
import com.civicfix.exception.DuplicateResourceException;
import com.civicfix.model.Role;
import com.civicfix.model.User;
import com.civicfix.repository.RoleRepository;
import com.civicfix.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    // Real encoder so we can verify the stored value is a genuine BCrypt hash.
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, roleRepository, passwordEncoder);
    }

    private RegisterRequest validRequest() {
        RegisterRequest req = new RegisterRequest();
        req.setName("Ravi Kumar");
        req.setEmail("ravi@example.com");
        req.setPassword("Secret@123");
        req.setPhone("9999999999");
        return req;
    }

    @Test
    void registerCreatesCitizenUserWithHashedPassword() {
        when(userRepository.findByEmail("ravi@example.com")).thenReturn(Optional.empty());
        when(roleRepository.findByName("CITIZEN")).thenReturn(Optional.of(new Role(1L, "CITIZEN")));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(42L);
            return u;
        });

        UserResponse response = authService.register(validRequest());

        assertEquals("ravi@example.com", response.getEmail());
        assertEquals("CITIZEN", response.getRole());
        assertEquals(42L, response.getId());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        String storedPassword = captor.getValue().getPassword();

        // Password must be BCrypt hashed, never plain text.
        assertTrue(storedPassword.startsWith("$2"));
        assertNotEquals("Secret@123", storedPassword);
        assertTrue(passwordEncoder.matches("Secret@123", storedPassword));

        // Citizen role must be linked in user_roles.
        verify(userRepository).assignRole(42L, 1L);
    }

    @Test
    void registerRejectsDuplicateEmail() {
        User existing = new User();
        existing.setEmail("ravi@example.com");
        when(userRepository.findByEmail("ravi@example.com")).thenReturn(Optional.of(existing));

        assertThrows(DuplicateResourceException.class, () -> authService.register(validRequest()));
        verify(userRepository, never()).save(any());
    }

    @Test
    void registerFailsWhenCitizenRoleMissing() {
        when(userRepository.findByEmail("ravi@example.com")).thenReturn(Optional.empty());
        when(roleRepository.findByName("CITIZEN")).thenReturn(Optional.empty());

        assertThrows(com.civicfix.exception.ResourceNotFoundException.class,
                () -> authService.register(validRequest()));
        verify(userRepository, never()).save(any());
    }
}
