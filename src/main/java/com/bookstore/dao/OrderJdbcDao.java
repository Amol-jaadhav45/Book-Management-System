package com.bookstore.dao;

import com.bookstore.model.Order;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Explicit JDBC Transaction DAO demonstrating ACID properties:
 * Atomicity, Consistency, Isolation (SELECT ... FOR UPDATE), and Durability.
 */
@Repository
public class OrderJdbcDao {

    private final JdbcConnectionManager connectionManager;

    public OrderJdbcDao(JdbcConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }

    /**
     * Places an order atomically inside a JDBC transaction (locks stock, saves order + items, clears cart).
     */
    public Map<String, Object> placeOrderAcidTransaction(Long userId,
                                                         Order.PaymentMethod paymentMethod,
                                                         String couponCode,
                                                         String shippingAddress,
                                                         String notes) {
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            conn.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);

            // 1. Fetch cart and cart_items
            Long cartId = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM carts WHERE user_id = ?")) {
                ps.setLong(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) cartId = rs.getLong("id");
                }
            }
            if (cartId == null) {
                throw new RuntimeException("Cart is empty. Add books first.");
            }

            record CartLine(long bookId, int quantity) {}
            List<CartLine> cartLines = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT book_id, quantity FROM cart_items WHERE cart_id = ?")) {
                ps.setLong(1, cartId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        cartLines.add(new CartLine(rs.getLong("book_id"), rs.getInt("quantity")));
                    }
                }
            }
            if (cartLines.isEmpty()) {
                throw new RuntimeException("Cart is empty. Add books first.");
            }

            // 2. Lock books FOR UPDATE, check stock, compute subtotal
            record PricedLine(long bookId, String title, int qty, BigDecimal price, BigDecimal discountedPrice, BigDecimal lineTotal) {}
            List<PricedLine> pricedLines = new ArrayList<>();
            BigDecimal subtotal = BigDecimal.ZERO;

            String lockBookSql = "SELECT title, price, discounted_price, stock_quantity FROM books WHERE id = ? AND active = 1 FOR UPDATE";
            try (PreparedStatement lockPs = conn.prepareStatement(lockBookSql)) {
                for (CartLine line : cartLines) {
                    lockPs.setLong(1, line.bookId());
                    try (ResultSet rs = lockPs.executeQuery()) {
                        if (!rs.next()) {
                            throw new RuntimeException("Book not found or inactive: " + line.bookId());
                        }
                        String title = rs.getString("title");
                        BigDecimal price = rs.getBigDecimal("price");
                        BigDecimal disc = rs.getBigDecimal("discounted_price");
                        int stock = rs.getInt("stock_quantity");
                        if (stock < line.quantity()) {
                            throw new RuntimeException("Insufficient stock for '" + title + "'. Available: " + stock);
                        }
                        BigDecimal eff = (disc != null && disc.compareTo(BigDecimal.ZERO) > 0) ? disc : price;
                        BigDecimal lineTotal = eff.multiply(BigDecimal.valueOf(line.quantity()));
                        subtotal = subtotal.add(lineTotal);
                        pricedLines.add(new PricedLine(line.bookId(), title, line.quantity(), price, disc, lineTotal));
                    }
                }
            }

            // 3. Shipping, tax & coupon calculation
            BigDecimal shipping = subtotal.compareTo(BigDecimal.valueOf(499)) >= 0
                    ? BigDecimal.ZERO : BigDecimal.valueOf(49);
            BigDecimal tax = subtotal.multiply(BigDecimal.valueOf(0.05)).setScale(2, RoundingMode.HALF_UP);
            BigDecimal discount = BigDecimal.ZERO;
            String appliedCoupon = null;

            if (couponCode != null && !couponCode.isBlank()) {
                String normalized = couponCode.trim().toUpperCase();
                discount = applyCouponInTx(conn, normalized, subtotal);
                if (discount.compareTo(BigDecimal.ZERO) > 0) {
                    appliedCoupon = normalized;
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE coupons SET used_count = used_count + 1 WHERE UPPER(code) = ?")) {
                        ps.setString(1, normalized);
                        ps.executeUpdate();
                    }
                }
            }

            BigDecimal totalAmount = subtotal.add(shipping).add(tax).subtract(discount).max(BigDecimal.ZERO);
            String orderNumber = "ORD-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
            Order.PaymentStatus paymentStatus = paymentMethod == Order.PaymentMethod.CASH_ON_DELIVERY
                    ? Order.PaymentStatus.PENDING : Order.PaymentStatus.PAID;
            String txId = paymentStatus == Order.PaymentStatus.PAID
                    ? "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase() : null;
            LocalDateTime estimatedDelivery = LocalDateTime.now().plusDays(5);

            // Resolve shipping address cleanly (checkout input -> saved user address)
            String finalAddress = shippingAddress != null ? shippingAddress.trim() : "";
            if (finalAddress.isEmpty()) {
                try (PreparedStatement ps = conn.prepareStatement("SELECT shipping_address FROM users WHERE id = ?")) {
                    ps.setLong(1, userId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next() && rs.getString("shipping_address") != null) {
                            finalAddress = rs.getString("shipping_address").trim();
                        }
                    }
                }
            } else {
                // Save latest shipping address on user profile for future fast checkout
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE users SET shipping_address = ? WHERE id = ? AND (shipping_address IS NULL OR shipping_address = '')")) {
                    ps.setString(1, finalAddress);
                    ps.setLong(2, userId);
                    ps.executeUpdate();
                }
            }

            // 4. Insert Order
            long orderId;
            String insertOrderSql = """
                INSERT INTO orders (
                    order_number, user_id, subtotal, shipping_charge, tax_amount, discount_amount,
                    total_amount, status, payment_method, payment_status, payment_transaction_id,
                    coupon_code, shipping_address, notes, estimated_delivery
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
            try (PreparedStatement ps = conn.prepareStatement(insertOrderSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, orderNumber);
                ps.setLong(2, userId);
                ps.setBigDecimal(3, subtotal);
                ps.setBigDecimal(4, shipping);
                ps.setBigDecimal(5, tax);
                ps.setBigDecimal(6, discount);
                ps.setBigDecimal(7, totalAmount);
                ps.setString(8, Order.OrderStatus.CONFIRMED.name());
                ps.setString(9, paymentMethod.name());
                ps.setString(10, paymentStatus.name());
                if (txId != null) ps.setString(11, txId); else ps.setNull(11, Types.VARCHAR);
                if (appliedCoupon != null) ps.setString(12, appliedCoupon); else ps.setNull(12, Types.VARCHAR);
                if (!finalAddress.isEmpty()) ps.setString(13, finalAddress); else ps.setNull(13, Types.VARCHAR);
                if (notes != null && !notes.isBlank()) ps.setString(14, notes); else ps.setNull(14, Types.VARCHAR);
                ps.setTimestamp(15, Timestamp.valueOf(estimatedDelivery));
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("Failed to retrieve generated order ID");
                    orderId = keys.getLong(1);
                }
            }

            // 5. Batch Insert OrderItems and decrement stock
            String insertItemSql = """
                INSERT INTO order_items (order_id, book_id, quantity, unit_price, discounted_price, total_price)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
            String updateStockSql = "UPDATE books SET stock_quantity = stock_quantity - ?, sold_count = sold_count + ? WHERE id = ?";

            try (PreparedStatement itemPs = conn.prepareStatement(insertItemSql);
                 PreparedStatement stockPs = conn.prepareStatement(updateStockSql)) {
                for (PricedLine line : pricedLines) {
                    itemPs.setLong(1, orderId);
                    itemPs.setLong(2, line.bookId());
                    itemPs.setInt(3, line.qty());
                    itemPs.setBigDecimal(4, line.price());
                    if (line.discountedPrice() != null) {
                        itemPs.setBigDecimal(5, line.discountedPrice());
                    } else {
                        itemPs.setNull(5, Types.DECIMAL);
                    }
                    itemPs.setBigDecimal(6, line.lineTotal());
                    itemPs.addBatch();

                    stockPs.setInt(1, line.qty());
                    stockPs.setInt(2, line.qty());
                    stockPs.setLong(3, line.bookId());
                    stockPs.addBatch();
                }
                itemPs.executeBatch();
                stockPs.executeBatch();
            }

            // 6. Clear cart
            try (PreparedStatement clearPs = conn.prepareStatement("DELETE FROM cart_items WHERE cart_id = ?")) {
                clearPs.setLong(1, cartId);
                clearPs.executeUpdate();
            }

            // Commit checkout transaction
            conn.commit();

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("orderId", orderId);
            result.put("orderNumber", orderNumber);
            result.put("subtotal", subtotal);
            result.put("shippingCharge", shipping);
            result.put("taxAmount", tax);
            result.put("discountAmount", discount);
            result.put("totalAmount", totalAmount);
            result.put("status", Order.OrderStatus.CONFIRMED.name());
            result.put("paymentStatus", paymentStatus.name());
            return result;

        } catch (Exception ex) {
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {
                }
            }
            throw new RuntimeException(ex.getMessage(), ex);
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException ignored) {
                }
            }
        }
    }

    private BigDecimal applyCouponInTx(Connection conn, String code, BigDecimal subtotal) throws SQLException {
        String sql = "SELECT discount_type, discount_value, minimum_order_amount, maximum_discount, usage_limit, used_count, active, valid_from, valid_until FROM coupons WHERE UPPER(code) = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return BigDecimal.ZERO;
                boolean active = rs.getBoolean("active");
                int limit = rs.getInt("usage_limit");
                int used = rs.getInt("used_count");
                BigDecimal minOrder = rs.getBigDecimal("minimum_order_amount");
                if (!active || used >= limit || (minOrder != null && subtotal.compareTo(minOrder) < 0)) {
                    return BigDecimal.ZERO;
                }
                String type = rs.getString("discount_type");
                BigDecimal val = rs.getBigDecimal("discount_value");
                BigDecimal maxDisc = rs.getBigDecimal("maximum_discount");
                BigDecimal discount = "PERCENTAGE".equalsIgnoreCase(type)
                        ? subtotal.multiply(val).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                        : val;
                if (maxDisc != null && discount.compareTo(maxDisc) > 0) {
                    discount = maxDisc;
                }
                return discount.min(subtotal);
            }
        }
    }

    public List<Map<String, Object>> findOrdersForUser(Long userId) {
        String sql = """
            SELECT o.id, o.order_number, o.subtotal, o.shipping_charge, o.tax_amount,
                   o.discount_amount, o.total_amount, o.status, o.payment_method,
                   o.payment_status, o.coupon_code, o.shipping_address, o.ordered_at, o.estimated_delivery
            FROM orders o
            WHERE o.user_id = ?
            ORDER BY o.ordered_at DESC
            """;
        List<Map<String, Object>> orders = new ArrayList<>();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> order = new LinkedHashMap<>();
                    long orderId = rs.getLong("id");
                    order.put("id", orderId);
                    order.put("orderNumber", rs.getString("order_number"));
                    order.put("subtotal", rs.getBigDecimal("subtotal"));
                    order.put("shippingCharge", rs.getBigDecimal("shipping_charge"));
                    order.put("taxAmount", rs.getBigDecimal("tax_amount"));
                    order.put("discountAmount", rs.getBigDecimal("discount_amount"));
                    order.put("totalAmount", rs.getBigDecimal("total_amount"));
                    order.put("status", rs.getString("status"));
                    order.put("paymentMethod", rs.getString("payment_method"));
                    order.put("paymentStatus", rs.getString("payment_status"));
                    order.put("couponCode", rs.getString("coupon_code"));
                    order.put("shippingAddress", rs.getString("shipping_address"));
                    order.put("orderedAt", rs.getTimestamp("ordered_at") != null ? rs.getTimestamp("ordered_at").toLocalDateTime() : null);
                    order.put("estimatedDelivery", rs.getTimestamp("estimated_delivery") != null ? rs.getTimestamp("estimated_delivery").toLocalDateTime() : null);
                    order.put("items", findItemsForOrder(conn, orderId));
                    orders.add(order);
                }
            }
            return orders;
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error fetching user orders: " + ex.getMessage(), ex);
        }
    }

    private List<Map<String, Object>> findItemsForOrder(Connection conn, long orderId) throws SQLException {
        String sql = """
            SELECT oi.id, oi.book_id, oi.quantity, oi.unit_price, oi.discounted_price, oi.total_price,
                   b.title, b.author, b.cover_image_url
            FROM order_items oi
            JOIN books b ON oi.book_id = b.id
            WHERE oi.order_id = ?
            """;
        List<Map<String, Object>> items = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getLong("id"));
                    row.put("bookId", rs.getLong("book_id"));
                    row.put("title", rs.getString("title"));
                    row.put("author", rs.getString("author"));
                    row.put("coverImageUrl", rs.getString("cover_image_url"));
                    row.put("quantity", rs.getInt("quantity"));
                    row.put("unitPrice", rs.getBigDecimal("unit_price"));
                    row.put("discountedPrice", rs.getBigDecimal("discounted_price"));
                    row.put("totalPrice", rs.getBigDecimal("total_price"));
                    items.add(row);
                }
            }
        }
        return items;
    }

    public List<long[]> findCoPurchasedBookPairs() {
        String sql = """
            SELECT a.book_id AS b1, b.book_id AS b2
            FROM order_items a
            JOIN order_items b ON a.order_id = b.order_id AND a.book_id < b.book_id
            """;
        List<long[]> pairs = new ArrayList<>();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                pairs.add(new long[]{rs.getLong("b1"), rs.getLong("b2")});
            }
            return pairs;
        } catch (SQLException ex) {
            return pairs;
        }
    }

    public Map<String, Object> findById(Long id) {
        String sql = "SELECT * FROM orders WHERE id = ?";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return mapOrderSummary(conn, rs);
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error fetching order: " + ex.getMessage(), ex);
        }
    }

    public Map<String, Object> findByOrderNumber(String orderNumber) {
        String sql = "SELECT * FROM orders WHERE order_number = ?";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, orderNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return mapOrderSummary(conn, rs);
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error fetching order by number: " + ex.getMessage(), ex);
        }
    }

    public List<Map<String, Object>> findAllOrdersForAdmin() {
        String sql = """
            SELECT o.id AS order_id, o.order_number, o.user_id,
                   CONCAT(u.first_name, ' ', u.last_name) AS customer_name,
                   u.email AS customer_email,
                   o.total_amount, o.status, o.payment_method, o.payment_status, o.ordered_at,
                   COALESCE(SUM(oi.quantity), 0) AS total_units
            FROM orders o
            JOIN users u ON o.user_id = u.id
            LEFT JOIN order_items oi ON oi.order_id = o.id
            GROUP BY o.id, o.order_number, o.user_id, u.first_name, u.last_name, u.email,
                     o.total_amount, o.status, o.payment_method, o.payment_status, o.ordered_at
            ORDER BY o.ordered_at DESC
            LIMIT 100
            """;
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("orderId", rs.getLong("order_id"));
                row.put("orderNumber", rs.getString("order_number"));
                row.put("customerName", rs.getString("customer_name"));
                row.put("customerEmail", rs.getString("customer_email"));
                row.put("totalAmount", rs.getBigDecimal("total_amount"));
                row.put("status", rs.getString("status"));
                row.put("paymentMethod", rs.getString("payment_method"));
                row.put("paymentStatus", rs.getString("payment_status"));
                row.put("orderedAt", rs.getTimestamp("ordered_at") != null ? rs.getTimestamp("ordered_at").toLocalDateTime() : null);
                row.put("totalUnits", rs.getInt("total_units"));
                rows.add(row);
            }
            return rows;
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error fetching all orders: " + ex.getMessage(), ex);
        }
    }

    public Order.OrderStatus returnOrderAtomically(Long orderId, Long actorUserId, boolean isAdmin) {
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);

            long ownerId;
            String currentStatus;
            try (PreparedStatement ps = conn.prepareStatement("SELECT user_id, status FROM orders WHERE id = ? FOR UPDATE")) {
                ps.setLong(1, orderId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new RuntimeException("Order not found: " + orderId);
                    ownerId = rs.getLong("user_id");
                    currentStatus = rs.getString("status");
                }
            }

            if (!isAdmin && ownerId != actorUserId) {
                throw new AccessDeniedException("You can only return your own orders");
            }
            if (!"DELIVERED".equals(currentStatus)) {
                throw new IllegalArgumentException("Only DELIVERED orders can be returned");
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE orders SET status = 'RETURNED', payment_status = 'REFUNDED', updated_at = CURRENT_TIMESTAMP WHERE id = ?")) {
                ps.setLong(1, orderId);
                ps.executeUpdate();
            }

            restoreStockForOrder(conn, orderId);
            conn.commit();
            return Order.OrderStatus.RETURNED;
        } catch (RuntimeException ex) {
            if (conn != null) try { conn.rollback(); } catch (SQLException ignored) {}
            throw ex;
        } catch (Exception ex) {
            if (conn != null) try { conn.rollback(); } catch (SQLException ignored) {}
            throw new RuntimeException("JDBC error returning order: " + ex.getMessage(), ex);
        } finally {
            if (conn != null) {
                try { conn.setAutoCommit(true); conn.close(); } catch (SQLException ignored) {}
            }
        }
    }

    private void restoreStockForOrder(Connection conn, Long orderId) throws SQLException {
        List<long[]> lineItems = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT book_id, quantity FROM order_items WHERE order_id = ?")) {
            ps.setLong(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lineItems.add(new long[]{rs.getLong("book_id"), rs.getInt("quantity")});
                }
            }
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE books SET stock_quantity = stock_quantity + ?, sold_count = GREATEST(0, sold_count - ?) WHERE id = ?")) {
            for (long[] pair : lineItems) {
                ps.setInt(1, (int) pair[1]);
                ps.setInt(2, (int) pair[1]);
                ps.setLong(3, pair[0]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public Order.OrderStatus cancelOrderAtomically(Long orderId, Long actorUserId, boolean isAdmin) {
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);

            long ownerId;
            String currentStatus;
            try (PreparedStatement ps = conn.prepareStatement("SELECT user_id, status FROM orders WHERE id = ? FOR UPDATE")) {
                ps.setLong(1, orderId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new RuntimeException("Order not found: " + orderId);
                    ownerId = rs.getLong("user_id");
                    currentStatus = rs.getString("status");
                }
            }

            if (!isAdmin && ownerId != actorUserId) {
                throw new AccessDeniedException("You can only cancel your own orders");
            }
            if ("CANCELLED".equals(currentStatus)) {
                throw new IllegalArgumentException("Order is already cancelled");
            }
            if ("SHIPPED".equals(currentStatus) || "DELIVERED".equals(currentStatus) || "RETURNED".equals(currentStatus)) {
                throw new IllegalArgumentException("Order cannot be cancelled once " + currentStatus);
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE orders SET status = 'CANCELLED', updated_at = CURRENT_TIMESTAMP WHERE id = ?")) {
                ps.setLong(1, orderId);
                ps.executeUpdate();
            }

            restoreStockForOrder(conn, orderId);

            conn.commit();
            return Order.OrderStatus.CANCELLED;
        } catch (RuntimeException ex) {
            if (conn != null) try { conn.rollback(); } catch (SQLException ignored) {}
            throw ex;
        } catch (Exception ex) {
            if (conn != null) try { conn.rollback(); } catch (SQLException ignored) {}
            throw new RuntimeException("JDBC error cancelling order: " + ex.getMessage(), ex);
        } finally {
            if (conn != null) {
                try { conn.setAutoCommit(true); conn.close(); } catch (SQLException ignored) {}
            }
        }
    }

    public Order.OrderStatus updateStatus(Long orderId, Order.OrderStatus newStatus) {
        String sql = newStatus == Order.OrderStatus.DELIVERED
                ? "UPDATE orders SET status = ?, payment_status = 'PAID', delivered_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE id = ?"
                : "UPDATE orders SET status = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newStatus.name());
            ps.setLong(2, orderId);
            int affected = ps.executeUpdate();
            if (affected == 0) throw new RuntimeException("Order not found: " + orderId);
            return newStatus;
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error updating order status: " + ex.getMessage(), ex);
        }
    }

    private Map<String, Object> mapOrderSummary(Connection conn, ResultSet rs) throws SQLException {
        long orderId = rs.getLong("id");
        Map<String, Object> order = new LinkedHashMap<>();
        order.put("id", orderId);
        order.put("userId", rs.getLong("user_id"));
        order.put("orderNumber", rs.getString("order_number"));
        order.put("subtotal", rs.getBigDecimal("subtotal"));
        order.put("shippingCharge", rs.getBigDecimal("shipping_charge"));
        order.put("taxAmount", rs.getBigDecimal("tax_amount"));
        order.put("discountAmount", rs.getBigDecimal("discount_amount"));
        order.put("totalAmount", rs.getBigDecimal("total_amount"));
        order.put("status", rs.getString("status"));
        order.put("paymentMethod", rs.getString("payment_method"));
        order.put("paymentStatus", rs.getString("payment_status"));
        order.put("couponCode", rs.getString("coupon_code"));
        order.put("shippingAddress", rs.getString("shipping_address"));
        order.put("orderedAt", rs.getTimestamp("ordered_at") != null ? rs.getTimestamp("ordered_at").toLocalDateTime() : null);
        order.put("items", findItemsForOrder(conn, orderId));
        return order;
    }
}
