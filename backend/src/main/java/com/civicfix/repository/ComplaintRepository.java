package com.civicfix.repository;

import com.civicfix.dto.ComplaintFilter;
import com.civicfix.model.Complaint;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class ComplaintRepository {

    private final JdbcTemplate jdbcTemplate;

    public ComplaintRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<Complaint> complaintRowMapper = (rs, rowNum) -> {
        Complaint c = new Complaint();
        c.setId(rs.getLong("id"));
        c.setComplaintCode(rs.getString("complaint_code"));
        c.setCitizenId(rs.getObject("citizen_id", Long.class));
        c.setCategory(rs.getString("category"));
        c.setDescription(rs.getString("description"));
        c.setLocation(rs.getString("location"));
        c.setLatitude(rs.getBigDecimal("latitude"));
        c.setLongitude(rs.getBigDecimal("longitude"));
        c.setPriority(rs.getString("priority"));
        c.setStatus(rs.getString("status"));
        c.setDepartmentId(rs.getObject("department_id", Long.class));
        c.setSlaDueAt(rs.getTimestamp("sla_due_at") != null
                ? rs.getTimestamp("sla_due_at").toLocalDateTime() : null);
        c.setResolutionRemarks(rs.getString("resolution_remarks"));
        c.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        c.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
        return c;
    };

    // Same mapping plus citizen/department names from JOINs.
    private final RowMapper<Complaint> complaintDetailRowMapper = (rs, rowNum) -> {
        Complaint c = complaintRowMapper.mapRow(rs, rowNum);
        c.setCitizenName(rs.getString("citizen_name"));
        c.setDepartmentName(rs.getString("department_name"));
        return c;
    };

    private static final String DETAIL_SELECT =
            "SELECT c.*, u.name AS citizen_name, d.name AS department_name " +
            "FROM complaints c " +
            "JOIN users u ON u.id = c.citizen_id " +
            "LEFT JOIN departments d ON d.id = c.department_id ";

    public List<Complaint> findAll() {
        return jdbcTemplate.query(
                DETAIL_SELECT + "ORDER BY c.created_at DESC", complaintDetailRowMapper);
    }

    public Optional<Complaint> findById(Long id) {
        return jdbcTemplate.query(
                DETAIL_SELECT + "WHERE c.id = ?", complaintDetailRowMapper, id)
                .stream().findFirst();
    }

    public Complaint save(Complaint complaint) {
        String sql = "INSERT INTO complaints (complaint_code, citizen_id, category, description, " +
                "location, latitude, longitude, priority, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, complaint.getComplaintCode());
            ps.setLong(2, complaint.getCitizenId());
            ps.setString(3, complaint.getCategory());
            ps.setString(4, complaint.getDescription());
            ps.setString(5, complaint.getLocation());
            if (complaint.getLatitude() != null) ps.setBigDecimal(6, complaint.getLatitude());
            else ps.setNull(6, java.sql.Types.DECIMAL);
            if (complaint.getLongitude() != null) ps.setBigDecimal(7, complaint.getLongitude());
            else ps.setNull(7, java.sql.Types.DECIMAL);
            ps.setString(8, complaint.getPriority() == null ? "MEDIUM" : complaint.getPriority());
            ps.setString(9, complaint.getStatus() == null ? "SUBMITTED" : complaint.getStatus());
            return ps;
        }, keyHolder);

        complaint.setId(keyHolder.getKey().longValue());
        return complaint;
    }

    public int updateComplaintCode(Long id, String code) {
        return jdbcTemplate.update("UPDATE complaints SET complaint_code = ? WHERE id = ?", code, id);
    }

    public int updateStatus(Long id, String status) {
        return jdbcTemplate.update("UPDATE complaints SET status = ? WHERE id = ?", status, id);
    }

    public int assignToDepartment(Long id, Long departmentId, LocalDateTime slaDueAt) {
        return jdbcTemplate.update(
                "UPDATE complaints SET department_id = ?, sla_due_at = ? WHERE id = ?",
                departmentId, slaDueAt, id);
    }

    public int setPriority(Long id, String priority) {
        return jdbcTemplate.update("UPDATE complaints SET priority = ? WHERE id = ?", priority, id);
    }

    /** Updates priority AND its SLA deadline atomically (single UPDATE). */
    public int updatePriorityAndSla(Long id, String priority, LocalDateTime slaDueAt) {
        return jdbcTemplate.update(
                "UPDATE complaints SET priority = ?, sla_due_at = ? WHERE id = ?",
                priority, slaDueAt, id);
    }

    public int setResolutionRemarks(Long id, String remarks) {
        return jdbcTemplate.update("UPDATE complaints SET resolution_remarks = ? WHERE id = ?", remarks, id);
    }

    // ------------------------------------------------------------------
    // Dynamic filtered search with pagination.
    // Every user-supplied value goes through "?" parameters — never
    // concatenated into the SQL string.
    // ------------------------------------------------------------------

    public List<Complaint> search(ComplaintFilter filter, Long citizenId) {
        StringBuilder sql = new StringBuilder(DETAIL_SELECT).append("WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        appendFilters(sql, params, filter, citizenId);
        sql.append("ORDER BY c.created_at DESC LIMIT ? OFFSET ?");
        params.add(filter.getSize());
        params.add(filter.getPage() * filter.getSize());
        return jdbcTemplate.query(sql.toString(), complaintDetailRowMapper, params.toArray());
    }

    public long count(ComplaintFilter filter, Long citizenId) {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) FROM complaints c WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        appendFilters(sql, params, filter, citizenId);
        Long result = jdbcTemplate.queryForObject(sql.toString(), Long.class, params.toArray());
        return result == null ? 0 : result;
    }

    private void appendFilters(StringBuilder sql, List<Object> params,
                               ComplaintFilter f, Long citizenId) {
        if (citizenId != null) {
            sql.append("AND c.citizen_id = ? ");
            params.add(citizenId);
        }
        if (f.getCategory() != null && !f.getCategory().isBlank()) {
            sql.append("AND c.category = ? ");
            params.add(f.getCategory());
        }
        if (f.getStatus() != null && !f.getStatus().isBlank()) {
            sql.append("AND c.status = ? ");
            params.add(f.getStatus());
        }
        if (f.getPriority() != null && !f.getPriority().isBlank()) {
            sql.append("AND c.priority = ? ");
            params.add(f.getPriority());
        }
        if (f.getDepartmentId() != null) {
            sql.append("AND c.department_id = ? ");
            params.add(f.getDepartmentId());
        }
        if (f.getLocation() != null && !f.getLocation().isBlank()) {
            sql.append("AND c.location LIKE ? ");
            params.add("%" + f.getLocation() + "%");
        }
        if (f.getDateFrom() != null) {
            sql.append("AND c.created_at >= ? ");
            params.add(f.getDateFrom());
        }
        if (f.getDateTo() != null) {
            sql.append("AND c.created_at <= ? ");
            params.add(f.getDateTo());
        }
    }

    // ---------------- Dashboard / stats queries ----------------

    public long countAll() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM complaints", Long.class);
    }

    public long countOverdue() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM complaints WHERE sla_due_at IS NOT NULL " +
                "AND sla_due_at < NOW() AND status NOT IN ('RESOLVED','CITIZEN_CONFIRMED','REJECTED')",
                Long.class);
    }

    public List<Complaint> findOverdue() {
        return jdbcTemplate.query(
                DETAIL_SELECT + "WHERE c.sla_due_at IS NOT NULL AND c.sla_due_at < NOW() " +
                "AND c.status NOT IN ('RESOLVED','CITIZEN_CONFIRMED','REJECTED') " +
                "ORDER BY c.sla_due_at ASC",
                complaintDetailRowMapper);
    }

    /** Complaints assigned to a staff member, newest first. */
    public List<Complaint> findByStaffId(Long staffId) {
        return jdbcTemplate.query(
                DETAIL_SELECT + "JOIN staff_assignments sa ON sa.complaint_id = c.id " +
                "WHERE sa.staff_id = ? ORDER BY c.created_at DESC",
                complaintDetailRowMapper, staffId);
    }

    public java.util.Map<String, Long> countGroupedByDepartment() {
        String sql = "SELECT COALESCE(d.name, 'UNASSIGNED') AS dept, COUNT(*) AS cnt " +
                "FROM complaints c LEFT JOIN departments d ON d.id = c.department_id " +
                "GROUP BY dept";
        return jdbcTemplate.query(sql, rs -> {
            java.util.Map<String, Long> map = new java.util.LinkedHashMap<>();
            while (rs.next()) {
                map.put(rs.getString("dept"), rs.getLong("cnt"));
            }
            return map;
        });
    }

    public long countResolved() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM complaints WHERE status IN ('RESOLVED','CITIZEN_CONFIRMED')",
                Long.class);
    }

    /** Average hours from complaint creation to its ACTUAL resolution time.
     *
     *  The resolution timestamp comes from complaint_history — the first
     *  entry where to_status became RESOLVED or CITIZEN_CONFIRMED — NOT from
     *  complaints.updated_at, which changes on ANY later update (comments,
     *  priority changes, reassignment) and would skew the average.
     *
     *  Only complaints whose CURRENT status is resolved/confirmed are
     *  counted, each exactly once (GROUP BY complaint_id + JOIN), and the
     *  result is NULL when nothing has been resolved yet. */
    public Double avgResolutionHours() {
        return jdbcTemplate.queryForObject(
                "SELECT AVG(TIMESTAMPDIFF(SECOND, c.created_at, h.resolved_at) / 3600.0) " +
                "FROM complaints c " +
                "JOIN (SELECT complaint_id, MIN(created_at) AS resolved_at " +
                "      FROM complaint_history " +
                "      WHERE to_status IN ('RESOLVED','CITIZEN_CONFIRMED') " +
                "      GROUP BY complaint_id) h ON h.complaint_id = c.id " +
                "WHERE c.status IN ('RESOLVED','CITIZEN_CONFIRMED')",
                Double.class);
    }

    public java.util.Map<String, Long> countGroupedBy(String column) {
        // column is chosen from a fixed whitelist in the service layer —
        // never from user input.
        String sql = "SELECT " + column + ", COUNT(*) AS cnt FROM complaints GROUP BY " + column;
        return jdbcTemplate.query(sql, rs -> {
            java.util.Map<String, Long> map = new java.util.LinkedHashMap<>();
            while (rs.next()) {
                map.put(String.valueOf(rs.getObject(1)), rs.getLong("cnt"));
            }
            return map;
        });
    }
}
