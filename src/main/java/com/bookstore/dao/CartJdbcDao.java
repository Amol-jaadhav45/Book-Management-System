package com.bookstore.dao;

import com.bookstore.model.Book;
import com.bookstore.model.Cart;
import com.bookstore.model.CartItem;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure JDBC Data Access Object for 'carts' and 'cart_items'.
 */
@Repository
public class CartJdbcDao {

    private final JdbcConnectionManager connectionManager;

    public CartJdbcDao(JdbcConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }

    public Cart getOrCreateCart(Long userId) {
        try (Connection conn = connectionManager.getConnection()) {
            long cartId = ensureCartId(conn, userId);
            Cart cart = new Cart();
            cart.setId(cartId);
            cart.setUserId(userId);
            cart.setCartItems(loadItems(conn, cartId));
            return cart;
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error loading cart: " + ex.getMessage(), ex);
        }
    }

    public Cart addToCart(Long userId, Long bookId, int quantity) {
        if (quantity <= 0) throw new IllegalArgumentException("Quantity must be positive");
        try (Connection conn = connectionManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int stock = getAvailableStock(conn, bookId);
                long cartId = ensureCartId(conn, userId);
                Integer existingQty = findCartItemQuantity(conn, cartId, bookId);
                if (existingQty != null) {
                    int newQty = existingQty + quantity;
                    if (newQty > stock) throw new RuntimeException("Only " + stock + " copies available in stock");
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE cart_items SET quantity = ? WHERE cart_id = ? AND book_id = ?")) {
                        ps.setInt(1, newQty);
                        ps.setLong(2, cartId);
                        ps.setLong(3, bookId);
                        ps.executeUpdate();
                    }
                } else {
                    if (quantity > stock) throw new RuntimeException("Only " + stock + " copies available in stock");
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO cart_items (cart_id, book_id, quantity) VALUES (?, ?, ?)")) {
                        ps.setLong(1, cartId);
                        ps.setLong(2, bookId);
                        ps.setInt(3, quantity);
                        ps.executeUpdate();
                    }
                }
                conn.commit();
            } catch (Exception ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error adding to cart: " + ex.getMessage(), ex);
        }
        return getOrCreateCart(userId);
    }

    public Cart updateQuantity(Long userId, Long bookId, int newQuantity) {
        if (newQuantity <= 0) return removeFromCart(userId, bookId);
        try (Connection conn = connectionManager.getConnection()) {
            int stock = getAvailableStock(conn, bookId);
            if (newQuantity > stock) throw new RuntimeException("Only " + stock + " copies available in stock");
            long cartId = ensureCartId(conn, userId);
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE cart_items SET quantity = ? WHERE cart_id = ? AND book_id = ?")) {
                ps.setInt(1, newQuantity);
                ps.setLong(2, cartId);
                ps.setLong(3, bookId);
                ps.executeUpdate();
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error updating cart: " + ex.getMessage(), ex);
        }
        return getOrCreateCart(userId);
    }

    public Cart removeFromCart(Long userId, Long bookId) {
        try (Connection conn = connectionManager.getConnection()) {
            long cartId = ensureCartId(conn, userId);
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM cart_items WHERE cart_id = ? AND book_id = ?")) {
                ps.setLong(1, cartId);
                ps.setLong(2, bookId);
                ps.executeUpdate();
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error removing cart item: " + ex.getMessage(), ex);
        }
        return getOrCreateCart(userId);
    }

    public void clearCart(Long userId) {
        try (Connection conn = connectionManager.getConnection()) {
            long cartId = ensureCartId(conn, userId);
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM cart_items WHERE cart_id = ?")) {
                ps.setLong(1, cartId);
                ps.executeUpdate();
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error clearing cart: " + ex.getMessage(), ex);
        }
    }

    private long ensureCartId(Connection conn, Long userId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM carts WHERE user_id = ?")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getLong("id");
            }
        }
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO carts (user_id) VALUES (?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, userId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getLong(1);
            }
        }
        throw new SQLException("Unable to create cart for user " + userId);
    }

    private int getAvailableStock(Connection conn, Long bookId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT stock_quantity, active FROM books WHERE id = ?")) {
            ps.setLong(1, bookId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || !rs.getBoolean("active")) throw new RuntimeException("Book not found");
                int stock = rs.getInt("stock_quantity");
                if (stock <= 0) throw new RuntimeException("Book is out of stock");
                return stock;
            }
        }
    }

    private Integer findCartItemQuantity(Connection conn, long cartId, long bookId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT quantity FROM cart_items WHERE cart_id = ? AND book_id = ?")) {
            ps.setLong(1, cartId);
            ps.setLong(2, bookId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt("quantity") : null;
            }
        }
    }

    private List<CartItem> loadItems(Connection conn, long cartId) throws SQLException {
        String sql = """
            SELECT ci.id AS ci_id, ci.quantity AS ci_qty, b.*
            FROM cart_items ci
            JOIN books b ON b.id = ci.book_id
            WHERE ci.cart_id = ?
            """;
        List<CartItem> items = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, cartId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Book book = BookJdbcDao.mapBookRow(rs);
                    CartItem item = new CartItem();
                    item.setId(rs.getLong("ci_id"));
                    item.setQuantity(rs.getInt("ci_qty"));
                    item.setBook(book);
                    items.add(item);
                }
            }
        }
        return items;
    }
}
