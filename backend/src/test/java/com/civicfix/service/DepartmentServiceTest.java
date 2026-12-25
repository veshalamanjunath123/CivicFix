package com.civicfix.service;

import com.civicfix.dto.DepartmentRequest;
import com.civicfix.dto.DepartmentUpdateRequest;
import com.civicfix.exception.DuplicateResourceException;
import com.civicfix.exception.ResourceNotFoundException;
import com.civicfix.model.Department;
import com.civicfix.repository.DepartmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for DepartmentService — create/update/activate departments.
 * DepartmentRepository is mocked: we test the business rules (duplicate
 * names, not-found handling) and verify the right repository calls happen.
 */
@ExtendWith(MockitoExtension.class)
class DepartmentServiceTest {

    @Mock private DepartmentRepository departmentRepository;

    private DepartmentService service;

    @BeforeEach
    void setUp() {
        service = new DepartmentService(departmentRepository);
    }

    private Department department(Long id, String name) {
        return new Department(id, name, null, true, LocalDateTime.now());
    }

    @Test
    void createSavesNewDepartment() {
        when(departmentRepository.findByNameIgnoreCase("Water Supply"))
                .thenReturn(Optional.empty());
        when(departmentRepository.save(any(Department.class)))
                .thenAnswer(inv -> {
                    Department d = inv.getArgument(0);
                    d.setId(10L);
                    return d;
                });

        DepartmentRequest req = new DepartmentRequest();
        req.setName("Water Supply");
        req.setDescription("Water and sewage complaints");

        Department result = service.create(req);

        assertEquals(10L, result.getId());
        assertEquals("Water Supply", result.getName());
        verify(departmentRepository).save(any(Department.class));
    }

    @Test
    void createRejectsDuplicateName() {
        // A department with this name already exists -> 409 Conflict.
        when(departmentRepository.findByNameIgnoreCase("Water Supply"))
                .thenReturn(Optional.of(department(3L, "Water Supply")));

        DepartmentRequest req = new DepartmentRequest();
        req.setName("Water Supply");

        assertThrows(DuplicateResourceException.class, () -> service.create(req));
        verify(departmentRepository, never()).save(any());
    }

    @Test
    void updateChangesNameAndDescription() {
        Department existing = department(3L, "Old Name");
        when(departmentRepository.findById(3L)).thenReturn(Optional.of(existing));
        when(departmentRepository.findByNameIgnoreCase("New Name"))
                .thenReturn(Optional.empty());

        DepartmentUpdateRequest req = new DepartmentUpdateRequest();
        req.setName("New Name");
        req.setDescription("Updated description");

        service.update(3L, req);

        verify(departmentRepository).update(argThat(d ->
                d.getId().equals(3L) && d.getName().equals("New Name")
                        && "Updated description".equals(d.getDescription())));
    }

    @Test
    void updateRejectsNameUsedByAnotherDepartment() {
        Department existing = department(3L, "My Dept");
        when(departmentRepository.findById(3L)).thenReturn(Optional.of(existing));
        // Another department (id 9) already owns the requested name.
        when(departmentRepository.findByNameIgnoreCase("Taken"))
                .thenReturn(Optional.of(department(9L, "Taken")));

        DepartmentUpdateRequest req = new DepartmentUpdateRequest();
        req.setName("Taken");

        assertThrows(DuplicateResourceException.class, () -> service.update(3L, req));
        verify(departmentRepository, never()).update(any());
    }

    @Test
    void updateAllowsKeepingOwnName() {
        // Renaming to the SAME name (case difference) must not count as a
        // duplicate — excludeId logic handles this.
        Department existing = department(3L, "Water Supply");
        when(departmentRepository.findById(3L)).thenReturn(Optional.of(existing));
        when(departmentRepository.findByNameIgnoreCase("water supply"))
                .thenReturn(Optional.of(existing)); // same row

        DepartmentUpdateRequest req = new DepartmentUpdateRequest();
        req.setName("water supply");

        assertDoesNotThrow(() -> service.update(3L, req));
    }

    @Test
    void deactivateSetsActiveFlag() {
        Department existing = department(3L, "Water Supply");
        when(departmentRepository.findById(3L)).thenReturn(Optional.of(existing));

        Department result = service.setActive(3L, false);

        verify(departmentRepository).setActive(3L, false);
        assertFalse(result.isActive());
    }

    @Test
    void unknownDepartmentReturnsNotFound() {
        when(departmentRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(99L));
    }

    @Test
    void listReturnsAllDepartments() {
        when(departmentRepository.findAll())
                .thenReturn(List.of(department(1L, "A"), department(2L, "B")));
        assertEquals(2, service.listAll().size());
    }
}
