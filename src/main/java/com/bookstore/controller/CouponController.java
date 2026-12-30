package com.bookstore.controller;

import com.bookstore.jdbc.DbmsInspectorJdbcDao;
import com.bookstore.model.Coupon;
import com.bookstore.repository.CouponRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * CouponController
 * Lists active coupons and validates discounts via Stored Procedure (sp_validate_coupon) using JDBC.
 */
@RestController
@RequestMapping("/api/coupons")
@CrossOrigin(origins = "*")
public class CouponController {

    private final CouponRepository couponRepository;
    private final DbmsInspectorJdbcDao dbmsInspectorJdbcDao;

    public CouponController(CouponRepository couponRepository, DbmsInspectorJdbcDao dbmsInspectorJdbcDao) {
        this.couponRepository = couponRepository;
        this.dbmsInspectorJdbcDao = dbmsInspectorJdbcDao;
    }

    @GetMapping
    public ResponseEntity<List<Coupon>> getActiveCoupons() {
        return ResponseEntity.ok(couponRepository.findAll().stream().filter(Coupon::isValid).toList());
    }

    @PostMapping("/validate")
    public ResponseEntity<Map<String, Object>> validateCoupon(@RequestBody Map<String, Object> payload) {
        String code = payload.getOrDefault("code", "").toString().trim();
        BigDecimal subtotal = new BigDecimal(payload.getOrDefault("subtotal", "0").toString());
        return ResponseEntity.ok(dbmsInspectorJdbcDao.validateCouponViaProcedure(code, subtotal));
    }
}
