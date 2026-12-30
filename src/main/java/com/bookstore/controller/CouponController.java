package com.bookstore.controller;

import com.bookstore.dao.CouponJdbcDao;
import com.bookstore.model.Coupon;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * CouponController
 * REST API for active coupons and checkout coupon validation.
 */
@RestController
@RequestMapping("/api/coupons")
public class CouponController {

    private final CouponJdbcDao couponJdbcDao;

    public CouponController(CouponJdbcDao couponJdbcDao) {
        this.couponJdbcDao = couponJdbcDao;
    }

    @GetMapping
    public ResponseEntity<List<Coupon>> getActiveCoupons() {
        return ResponseEntity.ok(couponJdbcDao.findAllActiveValid());
    }

    @PostMapping("/validate")
    public ResponseEntity<Map<String, Object>> validateCoupon(@RequestBody Map<String, Object> payload) {
        String code = payload.getOrDefault("code", "").toString().trim();
        BigDecimal subtotal = new BigDecimal(payload.getOrDefault("subtotal", "0").toString());
        return ResponseEntity.ok(couponJdbcDao.validateCoupon(code, subtotal));
    }
}
