package com.civicfix.repository;

import com.civicfix.model.HistoryEntry;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

@Repository
public class ComplaintHistoryRepository {

    private final JdbcTemplate jdbcTemplate;

    public ComplaintHistoryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<HistoryEntry> rowMapper = (rs, rowNum) -> {
        HistoryEntry h = new HistoryEntry();
        h.setId(rs.getLong("id"));
        h.setComplaintId(rs.getLong("complaint_id"));
        h.setChangedBy(rs.getLong("changed_by"));
        h.setChangedByName(rs.getString("changed_by_name"));
        h.setFromStatus(rs.getString("from_status"));
        h.setToStatus(rs.getString("to_status"));
        h.setRemarks(rs.getString("remarks"));
        h.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        return h;
    };

    public void insert(Long complaintId, Long changedBy, String fromStatus,
                       String toStatus, String remarks) {
        String sql = "INSERT INTO complaint_history (complaint_id, changed_by, from_status, to_status, remarks) " +
                "VALUES (?, ?, ?, ?, ?)";
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, complaintId);
            ps.setLong(2, changedBy);
            ps.setString(3, fromStatus);
            ps.setString(4, toStatus);
            ps.setString(5, remarks);
            return ps;
        }, new GeneratedKeyHolder());
    }

    public List<HistoryEntry> findByComplaintId(Long complaintId) {
        String sql = "SELECT h.*, u.name AS changed_by_name FROM complaint_history h " +
                "JOIN users u ON u.id = h.changed_by " +
                "WHERE h.complaint_id = ? ORDER BY h.created_at ASC, h.id ASC";
        return jdbcTemplate.query(sql, rowMapper, complaintId);
    }
}
