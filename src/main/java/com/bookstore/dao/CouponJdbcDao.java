package com.bookstore.dao;

import com.bookstore.model.Coupon;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure JDBC Data Access Object for 'coupons'.
 */
@Repository
public class CouponJdbcDao {

    private final JdbcConnectionManager connectionManager;

    public CouponJdbcDao(JdbcConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }

    public List<Coupon> findAllActiveValid() {
        String sql = "SELECT * FROM coupons WHERE active = 1 ORDER BY id ASC";
        List<Coupon> valid = new ArrayList<>();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Coupon c = mapRow(rs);
                if (c.isValid()) valid.add(c);
            }
            return valid;
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error loading coupons: " + ex.getMessage(), ex);
        }
    }

    public Map<String, Object> validateCoupon(String code, BigDecimal subtotal) {
        Map<String, Object> res = new LinkedHashMap<>();
        String normalized = code != null ? code.trim().toUpperCase() : "";
        res.put("code", normalized);
        res.put("valid", false);
        res.put("discount", BigDecimal.ZERO);

        if (normalized.isEmpty()) {
            res.put("message", "Coupon code is required");
            return res;
        }

        String sql = "SELECT * FROM coupons WHERE UPPER(code) = ? LIMIT 1";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, normalized);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    res.put("message", "Invalid coupon code");
                    return res;
                }
                Coupon c = mapRow(rs);
                LocalDateTime now = LocalDateTime.now();
                if (!Boolean.TRUE.equals(c.getActive())) {
                    res.put("message", "Coupon is inactive");
                    return res;
                }
                if (c.getUsedCount() >= c.getUsageLimit()) {
                    res.put("message", "Coupon usage limit reached");
                    return res;
                }
                if (c.getValidFrom() != null && now.isBefore(c.getValidFrom())) {
                    res.put("message", "Coupon is not active yet");
                    return res;
                }
                if (c.getValidUntil() != null && now.isAfter(c.getValidUntil())) {
                    res.put("message", "Coupon has expired");
                    return res;
                }
                if (c.getMinimumOrderAmount() != null && subtotal.compareTo(c.getMinimumOrderAmount()) < 0) {
                    res.put("message", "Minimum order of INR " + c.getMinimumOrderAmount() + " required");
                    return res;
                }

                BigDecimal discount = c.getDiscountType() == Coupon.DiscountType.PERCENTAGE
                        ? subtotal.multiply(c.getDiscountValue()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                        : c.getDiscountValue();
                if (c.getMaximumDiscount() != null && discount.compareTo(c.getMaximumDiscount()) > 0) {
                    discount = c.getMaximumDiscount();
                }
                discount = discount.min(subtotal).max(BigDecimal.ZERO);

                res.put("valid", true);
                res.put("discount", discount);
                res.put("message", "Coupon applied! Discount: INR " + discount);
                return res;
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error validating coupon: " + ex.getMessage(), ex);
        }
    }

    private Coupon mapRow(ResultSet rs) throws SQLException {
        Coupon c = new Coupon();
        c.setId(rs.getLong("id"));
        c.setCode(rs.getString("code"));
        c.setDescription(rs.getString("description"));
        c.setDiscountType(Coupon.DiscountType.valueOf(rs.getString("discount_type")));
        c.setDiscountValue(rs.getBigDecimal("discount_value"));
        c.setMinimumOrderAmount(rs.getBigDecimal("minimum_order_amount"));
        c.setMaximumDiscount(rs.getBigDecimal("maximum_discount"));
        c.setUsageLimit(rs.getInt("usage_limit"));
        c.setUsedCount(rs.getInt("used_count"));
        c.setPerUserLimit(rs.getInt("per_user_limit"));
        c.setActive(rs.getBoolean("active"));
        Timestamp vf = rs.getTimestamp("valid_from");
        Timestamp vu = rs.getTimestamp("valid_until");
        c.setValidFrom(vf != null ? vf.toLocalDateTime() : null);
        c.setValidUntil(vu != null ? vu.toLocalDateTime() : null);
        return c;
    }
}
