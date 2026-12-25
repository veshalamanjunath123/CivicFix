package com.civicfix.service;

import com.civicfix.dto.*;
import com.civicfix.exception.DuplicateResourceException;
import com.civicfix.exception.ResourceNotFoundException;
import com.civicfix.model.Department;
import com.civicfix.model.User;
import com.civicfix.repository.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Admin management of user accounts: staff creation/updates/activation and
 * citizen account viewing/activation. Passwords are BCrypt-hashed and never
 * returned; user-facing responses use UserResponse (no password field).
 *
 * Roles are always assigned server-side: this service only ever creates or
 * edits STAFF / reads CITIZEN accounts, so nobody can change their own role
 * or self-register as staff through the public API.
 */
@Service
public class AdminUserService {

    private static final String ROLE_STAFF = "STAFF";
    private static final String ROLE_CITIZEN = "CITIZEN";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final StaffAssignmentRepository assignmentRepository;
    private final ComplaintRepository complaintRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminUserService(UserRepository userRepository, RoleRepository roleRepository,
                            DepartmentRepository departmentRepository,
                            StaffAssignmentRepository assignmentRepository,
                            ComplaintRepository complaintRepository,
                            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.departmentRepository = departmentRepository;
        this.assignmentRepository = assignmentRepository;
        this.complaintRepository = complaintRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // ---------------- Staff accounts ----------------

    @Transactional
    public UserResponse createStaff(StaffRequest request) {
        userRepository.findByEmail(request.getEmail()).ifPresent(u -> {
            throw new DuplicateResourceException("Email already registered: " + request.getEmail());
        });
        Department department = requireActiveDepartment(request.getDepartmentId());

        User staff = new User();
        staff.setName(request.getName().trim());
        staff.setEmail(request.getEmail().trim().toLowerCase());
        // BCrypt hash — the plain text password is never stored or returned.
        staff.setPassword(passwordEncoder.encode(request.getPassword()));
        staff.setPhone(request.getPhone());
        staff.setDepartmentId(department.getId());
        User saved = userRepository.save(staff);

        Long staffRoleId = roleRepository.findByName(ROLE_STAFF)
                .orElseThrow(() -> new IllegalStateException("STAFF role not seeded"))
                .getId();
        userRepository.assignRole(saved.getId(), staffRoleId);
        return UserResponse.from(userRepository.findById(saved.getId()).orElse(saved));
    }

    public List<UserResponse> listStaff() {
        return userRepository.findByRole(ROLE_STAFF).stream()
                .map(UserResponse::from).toList();
    }

    public UserResponse getStaff(Long id) {
        return UserResponse.from(requireStaff(id));
    }

    public UserResponse updateStaff(Long id, StaffUpdateRequest request) {
        User staff = requireStaff(id);
        if (request.getName() != null && !request.getName().isBlank()) {
            staff.setName(request.getName().trim());
        }
        if (request.getPhone() != null) {
            staff.setPhone(request.getPhone());
        }
        if (request.getDepartmentId() != null) {
            staff.setDepartmentId(requireActiveDepartment(request.getDepartmentId()).getId());
        }
        userRepository.updateProfile(staff.getId(), staff.getName(), staff.getPhone(),
                staff.getDepartmentId());
        return UserResponse.from(userRepository.findById(id).orElse(staff));
    }

    public UserResponse setStaffActive(Long id, boolean active) {
        User staff = requireStaff(id);
        userRepository.setActive(id, active);
        return UserResponse.from(userRepository.findById(id).orElse(staff));
    }

    // ---------------- Citizen accounts ----------------

    public List<UserResponse> listCitizens() {
        return userRepository.findByRole(ROLE_CITIZEN).stream()
                .map(UserResponse::from).toList();
    }

    public UserResponse getCitizen(Long id) {
        return UserResponse.from(requireRole(id, ROLE_CITIZEN));
    }

    public UserResponse setCitizenActive(Long id, boolean active) {
        User citizen = requireRole(id, ROLE_CITIZEN);
        userRepository.setActive(id, active);
        return UserResponse.from(userRepository.findById(id).orElse(citizen));
    }

    // ---------------- Workload ----------------

    public List<StaffWorkload> staffWorkload() {
        return assignmentRepository.workloadSummary();
    }

    public List<StaffWorkload> staffWorkloadFor(Long staffId) {
        requireStaff(staffId);
        return assignmentRepository.workloadSummary().stream()
                .filter(w -> w.getStaffId().equals(staffId)).toList();
    }

    // ---------------- Helpers ----------------

    private User requireStaff(Long id) {
        return requireRole(id, ROLE_STAFF);
    }

    private User requireRole(Long id, String role) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
        if (!role.equals(user.getRole())) {
            throw new IllegalArgumentException("User " + id + " is not a " + role);
        }
        return user;
    }

    private Department requireActiveDepartment(Long departmentId) {
        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Department not found: " + departmentId));
        if (!department.isActive()) {
            throw new IllegalArgumentException(
                    "Cannot assign staff to an inactive department: " + department.getName());
        }
        return department;
    }
}
