package com.bookstore.dao;

import com.bookstore.model.Book;
import com.bookstore.model.User;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Pure JDBC Data Access Object for 'users' and 'user_wishlist' tables.
 */
@Repository
public class UserJdbcDao {

    private final JdbcConnectionManager connectionManager;

    public UserJdbcDao(JdbcConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }

    public Optional<User> findByEmail(String email) {
        String sql = "SELECT * FROM users WHERE LOWER(email) = LOWER(?)";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            try (ResultSet rs = ps.executeQuery()) {
                User user = rs.next() ? mapRow(rs) : null;
                return Optional.ofNullable(user);
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error finding user by email: " + ex.getMessage(), ex);
        }
    }

    public Optional<User> findById(Long id) {
        String sql = "SELECT * FROM users WHERE id = ?";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                User user = rs.next() ? mapRow(rs) : null;
                return Optional.ofNullable(user);
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error finding user by id: " + ex.getMessage(), ex);
        }
    }

    public boolean existsByEmail(String email) {
        String sql = "SELECT 1 FROM users WHERE LOWER(email) = LOWER(?)";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error checking email: " + ex.getMessage(), ex);
        }
    }

    public User insert(User user) {
        String sql = """
            INSERT INTO users (first_name, last_name, email, password, phone, shipping_address, role, mfa_enabled, active, email_verified)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getFirstName().trim());
            ps.setString(2, user.getLastName().trim());
            ps.setString(3, user.getEmail().trim().toLowerCase());
            ps.setString(4, user.getPassword());
            ps.setString(5, user.getPhone());
            ps.setString(6, user.getShippingAddress());
            ps.setString(7, user.getRole() != null ? user.getRole() : "ROLE_USER");
            ps.setBoolean(8, user.getMfaEnabled() == null || Boolean.TRUE.equals(user.getMfaEnabled()));
            ps.setBoolean(9, user.getActive() == null || Boolean.TRUE.equals(user.getActive()));
            ps.setBoolean(10, Boolean.TRUE.equals(user.getEmailVerified()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) user.setId(keys.getLong(1));
            }
            return findById(user.getId()).orElse(user);
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error inserting user: " + ex.getMessage(), ex);
        }
    }

    public User updateProfile(User user) {
        String sql = "UPDATE users SET first_name = ?, last_name = ?, phone = ?, shipping_address = ?, last_login = ? WHERE id = ?";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, user.getFirstName());
            ps.setString(2, user.getLastName());
            ps.setString(3, user.getPhone());
            ps.setString(4, user.getShippingAddress());
            if (user.getLastLogin() != null) {
                ps.setTimestamp(5, Timestamp.valueOf(user.getLastLogin()));
            } else {
                ps.setNull(5, Types.TIMESTAMP);
            }
            ps.setLong(6, user.getId());
            ps.executeUpdate();
            return findById(user.getId()).orElse(user);
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error updating user: " + ex.getMessage(), ex);
        }
    }

    public void updatePassword(Long userId, String encodedPassword) {
        String sql = "UPDATE users SET password = ? WHERE id = ?";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, encodedPassword);
            ps.setLong(2, userId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error updating password: " + ex.getMessage(), ex);
        }
    }

    public void updateMfaEnabled(Long userId, boolean enabled) {
        String sql = "UPDATE users SET mfa_enabled = ? WHERE id = ?";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, enabled);
            ps.setLong(2, userId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error updating MFA setting: " + ex.getMessage(), ex);
        }
    }

    public boolean toggleWishlist(Long userId, Long bookId) {
        String checkSql = "SELECT 1 FROM user_wishlist WHERE user_id = ? AND book_id = ?";
        String deleteSql = "DELETE FROM user_wishlist WHERE user_id = ? AND book_id = ?";
        String insertSql = "INSERT INTO user_wishlist (user_id, book_id) VALUES (?, ?)";
        try (Connection conn = connectionManager.getConnection()) {
            boolean exists;
            try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
                ps.setLong(1, userId);
                ps.setLong(2, bookId);
                try (ResultSet rs = ps.executeQuery()) {
                    exists = rs.next();
                }
            }
            if (exists) {
                try (PreparedStatement ps = conn.prepareStatement(deleteSql)) {
                    ps.setLong(1, userId);
                    ps.setLong(2, bookId);
                    ps.executeUpdate();
                }
                return false;
            } else {
                try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                    ps.setLong(1, userId);
                    ps.setLong(2, bookId);
                    ps.executeUpdate();
                }
                return true;
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error toggling wishlist: " + ex.getMessage(), ex);
        }
    }

    public List<Book> getWishlist(Long userId) {
        String sql = """
            SELECT b.* FROM books b
            JOIN user_wishlist w ON w.book_id = b.id
            WHERE w.user_id = ? AND b.active = 1
            ORDER BY w.added_at DESC
            """;
        List<Book> books = new ArrayList<>();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    books.add(BookJdbcDao.mapBookRow(rs));
                }
            }
            return books;
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error fetching wishlist: " + ex.getMessage(), ex);
        }
    }

    public long count() {
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM users");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getLong(1) : 0L;
        } catch (SQLException ex) {
            return 0L;
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        Timestamp created = rs.getTimestamp("created_at");
        Timestamp lastLogin = rs.getTimestamp("last_login");
        return User.builder()
                .id(rs.getLong("id"))
                .firstName(rs.getString("first_name"))
                .lastName(rs.getString("last_name"))
                .email(rs.getString("email"))
                .password(rs.getString("password"))
                .phone(rs.getString("phone"))
                .shippingAddress(rs.getString("shipping_address"))
                .role(rs.getString("role"))
                .mfaEnabled(rs.getBoolean("mfa_enabled"))
                .active(rs.getBoolean("active"))
                .emailVerified(rs.getBoolean("email_verified"))
                .createdAt(created != null ? created.toLocalDateTime() : null)
                .lastLogin(lastLogin != null ? lastLogin.toLocalDateTime() : null)
                .build();
    }
}
