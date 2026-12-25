package com.civicfix.service;

import com.civicfix.dto.StaffRequest;
import com.civicfix.dto.StaffUpdateRequest;
import com.civicfix.exception.DuplicateResourceException;
import com.civicfix.exception.ResourceNotFoundException;
import com.civicfix.model.Department;
import com.civicfix.model.Role;
import com.civicfix.model.User;
import com.civicfix.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for AdminUserService — staff account creation, updates,
 * activation, citizen listing and workload reporting.
 *
 * PasswordEncoder here is a REAL BCryptPasswordEncoder (not a mock):
 * hashing is cheap and it lets us prove the stored value is a real
 * BCrypt hash, not the plain text password.
 */
@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private DepartmentRepository departmentRepository;
    @Mock private StaffAssignmentRepository assignmentRepository;
    @Mock private ComplaintRepository complaintRepository;

    // Real encoder — BCrypt hashing is fast enough for tests.
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private AdminUserService service;

    @BeforeEach
    void setUp() {
        service = new AdminUserService(userRepository, roleRepository,
                departmentRepository, assignmentRepository, complaintRepository,
                passwordEncoder);
    }

    private Department activeDepartment() {
        return new Department(2L, "Public Works", null, true, LocalDateTime.now());
    }

    private User staffUser(Long id) {
        User u = new User();
        u.setId(id);
        u.setName("Staff Member");
        u.setEmail("staff@x.com");
        u.setRole("STAFF");
        u.setDepartmentId(2L);
        u.setActive(true);
        return u;
    }

    private StaffRequest validStaffRequest() {
        StaffRequest req = new StaffRequest();
        req.setName("New Staff");
        req.setEmail("newstaff@x.com");
        req.setPassword("Secret@123");
        req.setPhone("9999999999");
        req.setDepartmentId(2L);
        return req;
    }

    @Test
    void createStaffHashesPasswordAndAssignsStaffRole() {
        StaffRequest req = validStaffRequest();
        when(userRepository.findByEmail("newstaff@x.com")).thenReturn(Optional.empty());
        when(departmentRepository.findById(2L)).thenReturn(Optional.of(activeDepartment()));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(50L);
            return u;
        });
        Role staffRole = new Role();
        staffRole.setId(2L); staffRole.setName("STAFF");
        when(roleRepository.findByName("STAFF")).thenReturn(Optional.of(staffRole));
        when(userRepository.findById(50L)).thenReturn(Optional.of(staffUser(50L)));

        service.createStaff(req);

        // The stored password must be a BCrypt hash, never plain text.
        verify(userRepository).save(argThat(u -> {
            boolean hashed = u.getPassword() != null
                    && u.getPassword().startsWith("$2a$")
                    && !u.getPassword().equals("Secret@123");
            boolean deptSet = Long.valueOf(2L).equals(u.getDepartmentId());
            return hashed && deptSet;
        }));
        // Role must be STAFF — assigned server-side, not from the request.
        verify(userRepository).assignRole(50L, 2L);
    }

    @Test
    void createStaffRejectsDuplicateEmail() {
        StaffRequest req = validStaffRequest();
        when(userRepository.findByEmail("newstaff@x.com"))
                .thenReturn(Optional.of(staffUser(1L)));

        assertThrows(DuplicateResourceException.class, () -> service.createStaff(req));
        verify(userRepository, never()).save(any());
    }

    @Test
    void createStaffRequiresExistingDepartment() {
        StaffRequest req = validStaffRequest();
        when(userRepository.findByEmail("newstaff@x.com")).thenReturn(Optional.empty());
        when(departmentRepository.findById(2L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.createStaff(req));
    }

    @Test
    void createStaffRejectsInactiveDepartment() {
        StaffRequest req = validStaffRequest();
        Department inactive = new Department(2L, "Old Dept", null, false, LocalDateTime.now());
        when(userRepository.findByEmail("newstaff@x.com")).thenReturn(Optional.empty());
        when(departmentRepository.findById(2L)).thenReturn(Optional.of(inactive));

        assertThrows(IllegalArgumentException.class, () -> service.createStaff(req));
    }

    @Test
    void updateStaffChangesDepartmentAndProfile() {
        User existing = staffUser(7L);
        when(userRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(departmentRepository.findById(5L))
                .thenReturn(Optional.of(new Department(5L, "Water", null, true, LocalDateTime.now())));
        when(userRepository.findById(7L)).thenReturn(Optional.of(existing));

        StaffUpdateRequest req = new StaffUpdateRequest();
        req.setName("Renamed Staff");
        req.setDepartmentId(5L);

        service.updateStaff(7L, req);

        verify(userRepository).updateProfile(eq(7L), eq("Renamed Staff"),
                any(), eq(5L));
    }

    @Test
    void deactivateStaffSetsActiveFlag() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(staffUser(7L)));

        service.setStaffActive(7L, false);

        verify(userRepository).setActive(7L, false);
    }

    @Test
    void getCitizenRejectsStaffAccount() {
        // A staff user id passed to the citizen endpoint must be rejected —
        // role checks prevent cross-role operations.
        when(userRepository.findById(7L)).thenReturn(Optional.of(staffUser(7L)));
        assertThrows(IllegalArgumentException.class, () -> service.getCitizen(7L));
    }

    @Test
    void citizenOperationsOnlyTouchCitizenRole() {
        User citizen = new User();
        citizen.setId(3L); citizen.setEmail("c@x.com"); citizen.setRole("CITIZEN");
        citizen.setActive(true);
        when(userRepository.findByRole("CITIZEN")).thenReturn(List.of(citizen));

        var result = service.listCitizens();

        assertEquals(1, result.size());
        assertEquals("CITIZEN", result.get(0).getRole());
        // UserResponse has no password field — nothing sensitive is returned.
    }

    @Test
    void workloadDelegatesToRepository() {
        when(assignmentRepository.workloadSummary()).thenReturn(List.of());
        assertEquals(0, service.staffWorkload().size());
        verify(assignmentRepository).workloadSummary();
    }

    @Test
    void missingUserReturnsNotFound() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getStaff(999L));
    }
}
