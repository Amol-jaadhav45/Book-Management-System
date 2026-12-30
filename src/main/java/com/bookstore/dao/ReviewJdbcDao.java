package com.bookstore.dao;

import com.bookstore.model.Review;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure JDBC Data Access Object for 'reviews'.
 */
@Repository
public class ReviewJdbcDao {

    private final JdbcConnectionManager connectionManager;

    public ReviewJdbcDao(JdbcConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }

    public List<Review> findByBookId(Long bookId, int page, int size) {
        String sql = """
            SELECT r.*, CONCAT(u.first_name, ' ', u.last_name) AS author_name
            FROM reviews r
            JOIN users u ON u.id = r.user_id
            WHERE r.book_id = ?
            ORDER BY r.created_at DESC
            LIMIT ? OFFSET ?
            """;
        List<Review> list = new ArrayList<>();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, bookId);
            ps.setInt(2, size);
            ps.setInt(3, page * size);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Review r = new Review();
                    r.setId(rs.getLong("id"));
                    r.setUserId(rs.getLong("user_id"));
                    r.setBookId(rs.getLong("book_id"));
                    r.setAuthorName(rs.getString("author_name"));
                    r.setRating(rs.getInt("rating"));
                    r.setTitle(rs.getString("title"));
                    r.setComment(rs.getString("comment"));
                    r.setVerified(rs.getBoolean("verified"));
                    r.setHelpfulCount(rs.getInt("helpful_count"));
                    Timestamp ts = rs.getTimestamp("created_at");
                    r.setCreatedAt(ts != null ? ts.toLocalDateTime() : null);
                    list.add(r);
                }
            }
            return list;
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error loading reviews: " + ex.getMessage(), ex);
        }
    }

    public long countByBookId(Long bookId) {
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM reviews WHERE book_id = ?")) {
            ps.setLong(1, bookId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException ex) {
            return 0L;
        }
    }

    public boolean existsByUserIdAndBookId(Long userId, Long bookId) {
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM reviews WHERE user_id = ? AND book_id = ?")) {
            ps.setLong(1, userId);
            ps.setLong(2, bookId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            return false;
        }
    }

    public Long insert(Long userId, Long bookId, int rating, String title, String comment) {
        if (rating < 1 || rating > 5) throw new IllegalArgumentException("Rating must be 1..5");
        String insertSql = "INSERT INTO reviews (user_id, book_id, rating, title, comment, verified) VALUES (?, ?, ?, ?, ?, 1)";
        String syncSql = """
            UPDATE books SET
                rating = COALESCE((SELECT ROUND(AVG(rating), 1) FROM reviews WHERE book_id = ?), 0.0),
                review_count = (SELECT COUNT(*) FROM reviews WHERE book_id = ?)
            WHERE id = ?
            """;
        try (Connection conn = connectionManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                long newId = 0L;
                try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, userId);
                    ps.setLong(2, bookId);
                    ps.setInt(3, rating);
                    ps.setString(4, title.trim());
                    ps.setString(5, comment.trim());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) newId = keys.getLong(1);
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement(syncSql)) {
                    ps.setLong(1, bookId);
                    ps.setLong(2, bookId);
                    ps.setLong(3, bookId);
                    ps.executeUpdate();
                }
                conn.commit();
                return newId;
            } catch (Exception ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error inserting review: " + ex.getMessage(), ex);
        }
    }

    public int incrementHelpfulCount(Long bookId, Long reviewId) {
        String updateSql = "UPDATE reviews SET helpful_count = helpful_count + 1 WHERE id = ? AND book_id = ?";
        String selectSql = "SELECT helpful_count FROM reviews WHERE id = ? AND book_id = ?";
        try (Connection conn = connectionManager.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                ps.setLong(1, reviewId);
                ps.setLong(2, bookId);
                if (ps.executeUpdate() == 0) {
                    throw new IllegalArgumentException("Review not found");
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                ps.setLong(1, reviewId);
                ps.setLong(2, bookId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt("helpful_count") : 0;
                }
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error updating helpful vote: " + ex.getMessage(), ex);
        }
    }
}
