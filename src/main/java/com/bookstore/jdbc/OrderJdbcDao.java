package com.bookstore.jdbc;

import com.bookstore.model.Order;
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
    private final JdbcMetricsTracker metricsTracker;

    public OrderJdbcDao(JdbcConnectionManager connectionManager, JdbcMetricsTracker metricsTracker) {
        this.connectionManager = connectionManager;
        this.metricsTracker = metricsTracker;
    }

    /**
     * Executes an entire order checkout inside an explicit JDBC transaction:
     * 1. Reads user's cart items
     * 2. Locks book rows FOR UPDATE and verifies stock
     * 3. Validates coupon via Stored Procedure (or fallback query on H2)
     * 4. Inserts order + batch-inserts order_items
     * 5. Updates book stock (firing trg_books_stock_audit in MySQL)
     * 6. Clears cart_items
     * 7. Commits transaction (or rolls back completely on any failure)
     */
    public Map<String, Object> placeOrderAcidTransaction(Long userId,
                                                         Order.PaymentMethod paymentMethod,
                                                         String couponCode,
                                                         String notes) {
        long start = System.currentTimeMillis();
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

            // 4. Insert Order
            long orderId;
            String insertOrderSql = """
                INSERT INTO orders (
                    order_number, user_id, subtotal, shipping_charge, tax_amount, discount_amount,
                    total_amount, status, payment_method, payment_status, payment_transaction_id,
                    coupon_code, notes, estimated_delivery
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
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
                if (notes != null && !notes.isBlank()) ps.setString(13, notes); else ps.setNull(13, Types.VARCHAR);
                ps.setTimestamp(14, Timestamp.valueOf(estimatedDelivery));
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

            // 7. Commit ACID transaction
            conn.commit();
            metricsTracker.recordCommit("OrderJdbcDao.placeOrderAcidTransaction", System.currentTimeMillis() - start);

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
            result.put("transactionProtocol", "JDBC_ACID_MANUAL_COMMIT");
            return result;

        } catch (Exception ex) {
            if (conn != null) {
                try {
                    conn.rollback();
                    metricsTracker.recordRollback("OrderJdbcDao.placeOrderAcidTransaction", ex.getMessage());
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
                   o.payment_status, o.coupon_code, o.ordered_at, o.estimated_delivery
            FROM orders o
            WHERE o.user_id = ?
            ORDER BY o.ordered_at DESC
            """;
        long start = System.currentTimeMillis();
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
                    order.put("orderedAt", rs.getTimestamp("ordered_at") != null ? rs.getTimestamp("ordered_at").toLocalDateTime() : null);
                    order.put("estimatedDelivery", rs.getTimestamp("estimated_delivery") != null ? rs.getTimestamp("estimated_delivery").toLocalDateTime() : null);
                    order.put("items", findItemsForOrder(conn, orderId));
                    orders.add(order);
                }
            }
            metricsTracker.recordQuery("OrderJdbcDao.findOrdersForUser", sql, System.currentTimeMillis() - start);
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
}
