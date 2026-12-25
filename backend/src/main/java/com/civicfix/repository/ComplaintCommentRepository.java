package com.civicfix.repository;

import com.civicfix.model.Comment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

@Repository
public class ComplaintCommentRepository {

    private final JdbcTemplate jdbcTemplate;

    public ComplaintCommentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<Comment> rowMapper = (rs, rowNum) -> {
        Comment c = new Comment();
        c.setId(rs.getLong("id"));
        c.setComplaintId(rs.getLong("complaint_id"));
        c.setAuthorId(rs.getLong("author_id"));
        c.setAuthorName(rs.getString("author_name"));
        c.setAuthorRole(rs.getString("author_role"));
        c.setMessage(rs.getString("message"));
        c.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        return c;
    };

    public Comment save(Long complaintId, Long authorId, String message) {
        String sql = "INSERT INTO complaint_comments (complaint_id, author_id, message) VALUES (?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, complaintId);
            ps.setLong(2, authorId);
            ps.setString(3, message);
            return ps;
        }, keyHolder);

        Comment comment = new Comment();
        comment.setId(keyHolder.getKey().longValue());
        comment.setComplaintId(complaintId);
        comment.setAuthorId(authorId);
        comment.setMessage(message);
        return comment;
    }

    public List<Comment> findByComplaintId(Long complaintId) {
        String sql = "SELECT cm.*, u.name AS author_name, r.name AS author_role " +
                "FROM complaint_comments cm " +
                "JOIN users u ON u.id = cm.author_id " +
                "LEFT JOIN user_roles ur ON ur.user_id = u.id " +
                "LEFT JOIN roles r ON r.id = ur.role_id " +
                "WHERE cm.complaint_id = ? ORDER BY cm.created_at ASC";
        return jdbcTemplate.query(sql, rowMapper, complaintId);
    }
}
