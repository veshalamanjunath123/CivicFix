package com.civicfix.repository;

import com.civicfix.model.StaffAssignment;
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
public class StaffAssignmentRepository {

    private final JdbcTemplate jdbcTemplate;

    public StaffAssignmentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<StaffAssignment> rowMapper = (rs, rowNum) -> {
        StaffAssignment a = new StaffAssignment();
        a.setId(rs.getLong("id"));
        a.setComplaintId(rs.getLong("complaint_id"));
        a.setStaffId(rs.getLong("staff_id"));
        a.setStaffName(rs.getString("staff_name"));
        a.setDepartmentId(rs.getLong("department_id"));
        a.setDepartmentName(rs.getString("department_name"));
        a.setAssignedBy(rs.getLong("assigned_by"));
        a.setAssignedAt(rs.getTimestamp("assigned_at").toLocalDateTime());
        return a;
    };

    private static final String SELECT_JOIN =
            "SELECT a.*, u.name AS staff_name, d.name AS department_name " +
            "FROM staff_assignments a " +
            "JOIN users u ON u.id = a.staff_id " +
            "JOIN departments d ON d.id = a.department_id ";

    public StaffAssignment save(Long complaintId, Long staffId, Long departmentId, Long assignedBy) {
        // Upsert on the UNIQUE (complaint_id, staff_id) key so a reopened
        // complaint can be reassigned to the same staff member safely.
        String sql = "INSERT INTO staff_assignments (complaint_id, staff_id, department_id, assigned_by) " +
                "VALUES (?, ?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE assigned_at = CURRENT_TIMESTAMP, assigned_by = VALUES(assigned_by)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, complaintId);
            ps.setLong(2, staffId);
            ps.setLong(3, departmentId);
            ps.setLong(4, assignedBy);
            return ps;
        }, keyHolder);

        StaffAssignment a = new StaffAssignment();
        a.setId(keyHolder.getKey().longValue());
        a.setComplaintId(complaintId);
        a.setStaffId(staffId);
        a.setDepartmentId(departmentId);
        a.setAssignedBy(assignedBy);
        return a;
    }

    /** Removes all current assignments for a complaint (used before re-assigning
     *  so a previous staff member loses access immediately). */
    public int deleteByComplaintId(Long complaintId) {
        return jdbcTemplate.update("DELETE FROM staff_assignments WHERE complaint_id = ?", complaintId);
    }

    public Optional<StaffAssignment> findByComplaintId(Long complaintId) {
        return jdbcTemplate.query(
                SELECT_JOIN + "WHERE a.complaint_id = ?", rowMapper, complaintId)
                .stream().findFirst();
    }

    public boolean existsForStaff(Long complaintId, Long staffId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM staff_assignments WHERE complaint_id = ? AND staff_id = ?",
                Integer.class, complaintId, staffId);
        return count != null && count > 0;
    }

    /** All complaints currently assigned to a staff member, newest first. */
    public List<StaffAssignment> findByStaffId(Long staffId) {
        return jdbcTemplate.query(
                SELECT_JOIN + "WHERE a.staff_id = ? ORDER BY a.assigned_at DESC", rowMapper, staffId);
    }

    /** Workload per staff member: total assigned plus counts by complaint
     *  status. One GROUP BY query — no N+1 problem. */
    public List<com.civicfix.dto.StaffWorkload> workloadSummary() {
        String sql =
                "SELECT u.id AS staff_id, u.name AS staff_name, u.email, " +
                "       d.name AS department_name, " +
                "       COUNT(sa.id) AS total_assigned, " +
                "       SUM(c.status = 'IN_PROGRESS') AS in_progress, " +
                "       SUM(c.status IN ('RESOLVED','CITIZEN_CONFIRMED')) AS resolved, " +
                "       SUM(c.status = 'CITIZEN_CONFIRMED') AS confirmed " +
                "FROM users u " +
                "JOIN user_roles ur ON ur.user_id = u.id " +
                "JOIN roles r ON r.id = ur.role_id AND r.name = 'STAFF' " +
                "LEFT JOIN departments d ON d.id = u.department_id " +
                "LEFT JOIN staff_assignments sa ON sa.staff_id = u.id " +
                "LEFT JOIN complaints c ON c.id = sa.complaint_id " +
                "GROUP BY u.id, u.name, u.email, d.name " +
                "ORDER BY total_assigned DESC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            com.civicfix.dto.StaffWorkload w = new com.civicfix.dto.StaffWorkload();
            w.setStaffId(rs.getLong("staff_id"));
            w.setStaffName(rs.getString("staff_name"));
            w.setEmail(rs.getString("email"));
            w.setDepartmentName(rs.getString("department_name"));
            w.setTotalAssigned(rs.getLong("total_assigned"));
            w.setInProgress(rs.getLong("in_progress"));
            w.setResolved(rs.getLong("resolved"));
            w.setConfirmed(rs.getLong("confirmed"));
            return w;
        });
    }
}
