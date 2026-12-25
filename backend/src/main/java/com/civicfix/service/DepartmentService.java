package com.civicfix.service;

import com.civicfix.dto.DepartmentRequest;
import com.civicfix.dto.DepartmentUpdateRequest;
import com.civicfix.exception.DuplicateResourceException;
import com.civicfix.exception.ResourceNotFoundException;
import com.civicfix.model.Department;
import com.civicfix.repository.DepartmentRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/** Admin management of government departments. Departments are never
 *  hard-deleted (complaints reference them); they are deactivated instead,
 *  which blocks new assignments but preserves history. */
@Service
public class DepartmentService {

    private final DepartmentRepository departmentRepository;

    public DepartmentService(DepartmentRepository departmentRepository) {
        this.departmentRepository = departmentRepository;
    }

    public List<Department> listAll() {
        return departmentRepository.findAll();
    }

    public Department getById(Long id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found: " + id));
    }

    public Department create(DepartmentRequest request) {
        ensureNameAvailable(request.getName(), null);
        Department department = new Department();
        department.setName(request.getName().trim());
        department.setDescription(request.getDescription());
        return departmentRepository.save(department);
    }

    public Department update(Long id, DepartmentUpdateRequest request) {
        Department department = getById(id);
        if (request.getName() != null && !request.getName().isBlank()) {
            ensureNameAvailable(request.getName(), id);
            department.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            department.setDescription(request.getDescription());
        }
        departmentRepository.update(department);
        return departmentRepository.findById(id).orElse(department);
    }

    public Department setActive(Long id, boolean active) {
        Department department = getById(id);
        departmentRepository.setActive(id, active);
        department.setActive(active);
        return department;
    }

    /** Department names must be unique (case-insensitive). The UNIQUE index
     *  in the database is the final backstop; this gives a friendly 409. */
    private void ensureNameAvailable(String name, Long excludeId) {
        departmentRepository.findByNameIgnoreCase(name.trim()).ifPresent(existing -> {
            if (excludeId == null || !existing.getId().equals(excludeId)) {
                throw new DuplicateResourceException("Department name already exists: " + name);
            }
        });
    }
}
