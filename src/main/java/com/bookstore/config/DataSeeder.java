package com.bookstore.config;

import com.bookstore.model.Book;
import com.bookstore.model.Coupon;
import com.bookstore.model.User;
import com.bookstore.repository.BookRepository;
import com.bookstore.repository.CouponRepository;
import com.bookstore.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Idempotent DataSeeder fallback.
 * If the database already has seeded rows (e.g., from database/seed.sql), it does nothing.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final CouponRepository couponRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(BookRepository bookRepository,
                      UserRepository userRepository,
                      CouponRepository couponRepository,
                      PasswordEncoder passwordEncoder) {
        this.bookRepository = bookRepository;
        this.userRepository = userRepository;
        this.couponRepository = couponRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        try {
            if (bookRepository.count() == 0) {
                seedBooks();
            }
            if (userRepository.count() == 0) {
                seedUsers();
            }
            if (couponRepository.count() == 0) {
                seedCoupons();
            }
        } catch (Exception ex) {
            System.err.println("DataSeeder skipped/warning: " + ex.getMessage());
        }
    }

    private void seedBooks() {
        bookRepository.save(Book.builder()
            .title("The Alchemist").author("Paulo Coelho").isbn("978-0062315007")
            .price(new BigDecimal("599.00")).discountedPrice(new BigDecimal("349.00"))
            .genre("Fiction").language("English").pages(197).publisher("HarperOne")
            .publishedDate(LocalDate.of(1988, 1, 1))
            .description("A magical story about Santiago, an Andalusian shepherd boy who yearns to travel in search of a worldly treasure as extravagant as any ever found.")
            .stockQuantity(150).rating(4.8).reviewCount(2450).soldCount(5000)
            .featured(true).bestSeller(true).newArrival(false).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9780062315007-L.jpg").build());

        bookRepository.save(Book.builder()
            .title("Atomic Habits").author("James Clear").isbn("978-0735211292")
            .price(new BigDecimal("799.00")).discountedPrice(new BigDecimal("499.00"))
            .genre("Self-Help").language("English").pages(320).publisher("Avery")
            .publishedDate(LocalDate.of(2018, 10, 16))
            .description("Tiny Changes, Remarkable Results. An Easy & Proven Way to Build Good Habits & Break Bad Ones.")
            .stockQuantity(200).rating(4.9).reviewCount(8900).soldCount(12000)
            .featured(true).bestSeller(true).newArrival(false).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9780735211292-L.jpg").build());

        bookRepository.save(Book.builder()
            .title("Designing Data-Intensive Applications").author("Martin Kleppmann").isbn("978-1449373320")
            .price(new BigDecimal("1299.00")).discountedPrice(new BigDecimal("999.00"))
            .genre("Technology").language("English").pages(616).publisher("O'Reilly Media")
            .publishedDate(LocalDate.of(2017, 3, 16))
            .description("The Big Ideas Behind Reliable, Scalable, and Maintainable Systems — essential DBMS and distributed systems reading.")
            .stockQuantity(14).rating(4.9).reviewCount(5400).soldCount(6200)
            .featured(true).bestSeller(true).newArrival(true).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9781449373320-L.jpg").build());
    }

    private void seedUsers() {
        userRepository.save(User.builder()
            .firstName("Admin").lastName("User")
            .email("admin@bookstore.com")
            .password(passwordEncoder.encode("admin123"))
            .phone("+91-9000000001")
            .role("ROLE_ADMIN").active(true).emailVerified(true).build());

        userRepository.save(User.builder()
            .firstName("Rahul").lastName("Kumar")
            .email("rahul@gmail.com")
            .password(passwordEncoder.encode("password123"))
            .phone("+91-9876543210")
            .role("ROLE_USER").active(true).emailVerified(true).build());
    }

    private void seedCoupons() {
        couponRepository.save(Coupon.builder()
            .code("WELCOME20").description("20% off for new users")
            .discountType(Coupon.DiscountType.PERCENTAGE).discountValue(new BigDecimal("20"))
            .minimumOrderAmount(new BigDecimal("300")).maximumDiscount(new BigDecimal("200"))
            .usageLimit(1000).usedCount(0).active(true)
            .validFrom(LocalDateTime.now()).validUntil(LocalDateTime.now().plusYears(1)).build());

        couponRepository.save(Coupon.builder()
            .code("FLAT100").description("INR 100 off on orders above INR 500")
            .discountType(Coupon.DiscountType.FIXED_AMOUNT).discountValue(new BigDecimal("100"))
            .minimumOrderAmount(new BigDecimal("500")).maximumDiscount(new BigDecimal("100"))
            .usageLimit(500).usedCount(0).active(true)
            .validFrom(LocalDateTime.now()).validUntil(LocalDateTime.now().plusMonths(6)).build());

        couponRepository.save(Coupon.builder()
            .code("BOOK50").description("INR 50 off on orders above INR 200")
            .discountType(Coupon.DiscountType.FIXED_AMOUNT).discountValue(new BigDecimal("50"))
            .minimumOrderAmount(new BigDecimal("200")).maximumDiscount(new BigDecimal("50"))
            .usageLimit(200).usedCount(0).active(true)
            .validFrom(LocalDateTime.now()).validUntil(LocalDateTime.now().plusMonths(3)).build());
    }
}
