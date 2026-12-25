package com.civicfix.repository;

import com.civicfix.model.Attachment;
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
public class ComplaintAttachmentRepository {

    private final JdbcTemplate jdbcTemplate;

    public ComplaintAttachmentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<Attachment> rowMapper = (rs, rowNum) -> {
        Attachment a = new Attachment();
        a.setId(rs.getLong("id"));
        a.setComplaintId(rs.getLong("complaint_id"));
        a.setFilePath(rs.getString("file_path"));
        a.setFileType(rs.getString("file_type"));
        a.setUploadedBy(rs.getLong("uploaded_by"));
        a.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        return a;
    };

    public Attachment save(Long complaintId, String filePath, String fileType, Long uploadedBy) {
        String sql = "INSERT INTO complaint_attachments (complaint_id, file_path, file_type, uploaded_by) " +
                "VALUES (?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, complaintId);
            ps.setString(2, filePath);
            ps.setString(3, fileType);
            ps.setLong(4, uploadedBy);
            return ps;
        }, keyHolder);

        Attachment a = new Attachment();
        a.setId(keyHolder.getKey().longValue());
        a.setComplaintId(complaintId);
        a.setFilePath(filePath);
        a.setFileType(fileType);
        a.setUploadedBy(uploadedBy);
        return a;
    }

    public Optional<Attachment> findById(Long id) {
        return jdbcTemplate.query(
                "SELECT * FROM complaint_attachments WHERE id = ?", rowMapper, id)
                .stream().findFirst();
    }

    public List<Attachment> findByComplaintId(Long complaintId) {
        return jdbcTemplate.query(
                "SELECT * FROM complaint_attachments WHERE complaint_id = ? ORDER BY created_at ASC",
                rowMapper, complaintId);
    }
}
