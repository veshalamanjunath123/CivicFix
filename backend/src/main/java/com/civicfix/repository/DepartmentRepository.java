package com.civicfix.repository;

import com.civicfix.model.Department;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

@Repository
public class DepartmentRepository {

    private final JdbcTemplate jdbcTemplate;

    public DepartmentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<Department> rowMapper = (rs, rowNum) ->
            new Department(rs.getLong("id"), rs.getString("name"),
                    rs.getString("description"), rs.getBoolean("is_active"),
                    rs.getTimestamp("created_at").toLocalDateTime());

    public List<Department> findAll() {
        return jdbcTemplate.query("SELECT * FROM departments ORDER BY name", rowMapper);
    }

    public Optional<Department> findById(Long id) {
        return jdbcTemplate.query("SELECT * FROM departments WHERE id = ?", rowMapper, id)
                .stream().findFirst();
    }

    public Optional<Department> findByNameIgnoreCase(String name) {
        return jdbcTemplate.query(
                "SELECT * FROM departments WHERE LOWER(name) = LOWER(?)", rowMapper, name)
                .stream().findFirst();
    }

    public Department save(Department department) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO departments (name, description) VALUES (?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, department.getName());
            ps.setString(2, department.getDescription());
            return ps;
        }, keyHolder);
        department.setId(keyHolder.getKey().longValue());
        return department;
    }

    public void update(Department department) {
        jdbcTemplate.update(
                "UPDATE departments SET name = ?, description = ? WHERE id = ?",
                department.getName(), department.getDescription(), department.getId());
    }

    public void setActive(Long id, boolean active) {
        jdbcTemplate.update("UPDATE departments SET is_active = ? WHERE id = ?", active, id);
    }
}
