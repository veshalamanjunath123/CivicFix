package com.civicfix.repository;

import com.civicfix.model.User;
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
public class UserRepository {

    private final JdbcTemplate jdbcTemplate;

    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Joins users -> user_roles -> roles so each User carries its single role name.
    private final RowMapper<User> userRowMapper = (rs, rowNum) -> {
        User user = new User();
        user.setId(rs.getLong("id"));
        user.setName(rs.getString("name"));
        user.setEmail(rs.getString("email"));
        user.setPassword(rs.getString("password_hash"));
        user.setPhone(rs.getString("phone"));
        user.setDepartmentId(rs.getObject("department_id", Long.class));
        user.setActive(rs.getBoolean("is_active"));
        user.setRole(rs.getString("role_name"));
        user.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        user.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
        return user;
    };

    private static final String USER_SELECT =
            "SELECT u.*, r.name AS role_name FROM users u " +
            "LEFT JOIN user_roles ur ON ur.user_id = u.id " +
            "LEFT JOIN roles r ON r.id = ur.role_id ";

    public Optional<User> findByEmail(String email) {
        String sql = USER_SELECT + "WHERE u.email = ? LIMIT 1";
        return jdbcTemplate.query(sql, userRowMapper, email).stream().findFirst();
    }

    public Optional<User> findById(Long id) {
        String sql = USER_SELECT + "WHERE u.id = ? LIMIT 1";
        return jdbcTemplate.query(sql, userRowMapper, id).stream().findFirst();
    }

    public User save(User user) {
        String sql = "INSERT INTO users (name, email, password_hash, phone, department_id) VALUES (?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, user.getName());
            ps.setString(2, user.getEmail());
            ps.setString(3, user.getPassword());
            ps.setString(4, user.getPhone());
            if (user.getDepartmentId() != null) {
                ps.setLong(5, user.getDepartmentId());
            } else {
                ps.setNull(5, java.sql.Types.BIGINT);
            }
            return ps;
        }, keyHolder);

        user.setId(keyHolder.getKey().longValue());
        return user;
    }

    public void assignRole(Long userId, Long roleId) {
        jdbcTemplate.update("INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)", userId, roleId);
    }

    public List<User> findByRole(String roleName) {
        String sql = USER_SELECT + "WHERE r.name = ? ORDER BY u.name";
        return jdbcTemplate.query(sql, userRowMapper, roleName);
    }

    /** Updates the editable profile fields of a user (name, phone, department). */
    public void updateProfile(Long userId, String name, String phone, Long departmentId) {
        jdbcTemplate.update(
                "UPDATE users SET name = ?, phone = ?, department_id = ? WHERE id = ?",
                name, phone, departmentId, userId);
    }

    /** Activates or deactivates an account. Deactivated users cannot log in. */
    public void setActive(Long userId, boolean active) {
        jdbcTemplate.update("UPDATE users SET is_active = ? WHERE id = ?", active, userId);
    }
}
