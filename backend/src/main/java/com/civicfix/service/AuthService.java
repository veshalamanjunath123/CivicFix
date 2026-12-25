package com.civicfix.service;

import com.civicfix.dto.RegisterRequest;
import com.civicfix.dto.UserResponse;
import com.civicfix.exception.DuplicateResourceException;
import com.civicfix.exception.ResourceNotFoundException;
import com.civicfix.model.Role;
import com.civicfix.model.User;
import com.civicfix.repository.RoleRepository;
import com.civicfix.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    public static final String ROLE_CITIZEN = "CITIZEN";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, RoleRepository roleRepository,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Public registration always creates a CITIZEN account.
     * ADMIN and STAFF accounts are created via seeding or admin operations only.
     */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new DuplicateResourceException("An account with this email already exists");
        }

        Role citizenRole = roleRepository.findByName(ROLE_CITIZEN)
                .orElseThrow(() -> new ResourceNotFoundException("Role CITIZEN is not seeded in the database"));

        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        // BCrypt hash — the plain text password is never stored.
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone());
        user.setRole(ROLE_CITIZEN);

        User saved = userRepository.save(user);
        userRepository.assignRole(saved.getId(), citizenRole.getId());

        return UserResponse.from(saved);
    }
}
