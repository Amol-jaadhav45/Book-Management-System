package com.bookstore.config;

import com.bookstore.model.*;
import com.bookstore.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 🌱 DataSeeder
 * Runs automatically when the app starts (CommandLineRunner).
 * Inserts sample books, admin user, and coupons into the database.
 */
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final CouponRepository couponRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        // Only seed if database is empty
        if (bookRepository.count() == 0) {
            seedBooks();
            seedUsers();
            seedCoupons();
            System.out.println("✅ Sample data seeded successfully!");
        }
    }

    private void seedBooks() {
        bookRepository.save(Book.builder()
            .title("The Alchemist").author("Paulo Coelho").isbn("978-0062315007")
            .price(new BigDecimal("599")).discountedPrice(new BigDecimal("349"))
            .genre("Fiction").language("English").pages(197).publisher("HarperOne")
            .publishedDate(LocalDate.of(1988, 1, 1))
            .description("A magical story about Santiago, an Andalusian shepherd boy who yearns to travel in search of a worldly treasure as extravagant as any ever found.")
            .stockQuantity(150).rating(4.8).reviewCount(2450).soldCount(5000)
            .featured(true).bestSeller(true).newArrival(false).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9780062315007-L.jpg").build());

        bookRepository.save(Book.builder()
            .title("Atomic Habits").author("James Clear").isbn("978-0735211292")
            .price(new BigDecimal("799")).discountedPrice(new BigDecimal("499"))
            .genre("Self-Help").language("English").pages(320).publisher("Avery")
            .publishedDate(LocalDate.of(2018, 10, 16))
            .description("Tiny Changes, Remarkable Results. An Easy & Proven Way to Build Good Habits & Break Bad Ones.")
            .stockQuantity(200).rating(4.9).reviewCount(8900).soldCount(12000)
            .featured(true).bestSeller(true).newArrival(false).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9780735211292-L.jpg").build());

        bookRepository.save(Book.builder()
            .title("Harry Potter and the Philosopher's Stone").author("J.K. Rowling").isbn("978-0439708180")
            .price(new BigDecimal("499")).discountedPrice(new BigDecimal("299"))
            .genre("Fantasy").language("English").pages(309).publisher("Scholastic")
            .publishedDate(LocalDate.of(1997, 6, 26))
            .description("Harry Potter has never even heard of Hogwarts when the letters start dropping on the doormat at number four, Privet Drive.")
            .stockQuantity(300).rating(4.9).reviewCount(15000).soldCount(25000)
            .featured(true).bestSeller(true).newArrival(false).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9780439708180-L.jpg").build());

        bookRepository.save(Book.builder()
            .title("Rich Dad Poor Dad").author("Robert T. Kiyosaki").isbn("978-1612680194")
            .price(new BigDecimal("449")).discountedPrice(new BigDecimal("249"))
            .genre("Finance").language("English").pages(336).publisher("Plata Publishing")
            .publishedDate(LocalDate.of(1997, 4, 1))
            .description("What the Rich Teach Their Kids About Money That the Poor and Middle Class Do Not!")
            .stockQuantity(180).rating(4.7).reviewCount(6700).soldCount(9000)
            .featured(true).bestSeller(true).newArrival(false).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9781612680194-L.jpg").build());

        bookRepository.save(Book.builder()
            .title("The Psychology of Money").author("Morgan Housel").isbn("978-0857197689")
            .price(new BigDecimal("650")).discountedPrice(new BigDecimal("399"))
            .genre("Finance").language("English").pages(256).publisher("Harriman House")
            .publishedDate(LocalDate.of(2020, 9, 8))
            .description("Timeless lessons on wealth, greed, and happiness doing well with money isn't necessarily about what you know.")
            .stockQuantity(120).rating(4.8).reviewCount(4200).soldCount(7000)
            .featured(false).bestSeller(true).newArrival(true).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9780857197689-L.jpg").build());

        bookRepository.save(Book.builder()
            .title("To Kill a Mockingbird").author("Harper Lee").isbn("978-0061935466")
            .price(new BigDecimal("450")).discountedPrice(null)
            .genre("Classic").language("English").pages(336).publisher("Harper Perennial")
            .publishedDate(LocalDate.of(1960, 7, 11))
            .description("The unforgettable novel of a childhood in a sleepy Southern town and the crisis of conscience that rocked it.")
            .stockQuantity(90).rating(4.8).reviewCount(9100).soldCount(11000)
            .featured(false).bestSeller(true).newArrival(false).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9780061935466-L.jpg").build());

        bookRepository.save(Book.builder()
            .title("Deep Work").author("Cal Newport").isbn("978-1455586691")
            .price(new BigDecimal("699")).discountedPrice(new BigDecimal("449"))
            .genre("Self-Help").language("English").pages(304).publisher("Grand Central Publishing")
            .publishedDate(LocalDate.of(2016, 1, 5))
            .description("Rules for Focused Success in a Distracted World.")
            .stockQuantity(75).rating(4.7).reviewCount(3800).soldCount(6000)
            .featured(false).bestSeller(false).newArrival(true).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9781455586691-L.jpg").build());

        bookRepository.save(Book.builder()
            .title("1984").author("George Orwell").isbn("978-0451524935")
            .price(new BigDecimal("399")).discountedPrice(new BigDecimal("199"))
            .genre("Classic").language("English").pages(328).publisher("Signet Classic")
            .publishedDate(LocalDate.of(1949, 6, 8))
            .description("A dystopian social science fiction novel and cautionary tale. Winston Smith secretly hates the Party.")
            .stockQuantity(140).rating(4.7).reviewCount(11200).soldCount(18000)
            .featured(false).bestSeller(true).newArrival(false).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9780451524935-L.jpg").build());

        bookRepository.save(Book.builder()
            .title("Zero to One").author("Peter Thiel").isbn("978-0804139021")
            .price(new BigDecimal("599")).discountedPrice(new BigDecimal("379"))
            .genre("Business").language("English").pages(224).publisher("Crown Business")
            .publishedDate(LocalDate.of(2014, 9, 16))
            .description("Notes on Startups, or How to Build the Future.")
            .stockQuantity(60).rating(4.6).reviewCount(2900).soldCount(4500)
            .featured(false).bestSeller(false).newArrival(true).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9780804139021-L.jpg").build());

        bookRepository.save(Book.builder()
            .title("The Midnight Library").author("Matt Haig").isbn("978-0525559474")
            .price(new BigDecimal("549")).discountedPrice(new BigDecimal("349"))
            .genre("Fiction").language("English").pages(304).publisher("Viking")
            .publishedDate(LocalDate.of(2020, 9, 29))
            .description("Between life and death there is a library, and within that library, the shelves go on forever.")
            .stockQuantity(85).rating(4.5).reviewCount(5600).soldCount(8000)
            .featured(true).bestSeller(false).newArrival(true).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9780525559474-L.jpg").build());

        bookRepository.save(Book.builder()
            .title("Think and Grow Rich").author("Napoleon Hill").isbn("978-1585424337")
            .price(new BigDecimal("349")).discountedPrice(new BigDecimal("199"))
            .genre("Self-Help").language("English").pages(320).publisher("Thinking Grows Rich")
            .publishedDate(LocalDate.of(1937, 3, 26))
            .description("This book contains money-making secrets that can change your life.")
            .stockQuantity(200).rating(4.6).reviewCount(7800).soldCount(14000)
            .featured(false).bestSeller(true).newArrival(false).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9781585424337-L.jpg").build());

        bookRepository.save(Book.builder()
            .title("The Great Gatsby").author("F. Scott Fitzgerald").isbn("978-0743273565")
            .price(new BigDecimal("299")).discountedPrice(null)
            .genre("Classic").language("English").pages(180).publisher("Scribner")
            .publishedDate(LocalDate.of(1925, 4, 10))
            .description("A story of the fabulously wealthy Jay Gatsby and his love for the beautiful Daisy Buchanan.")
            .stockQuantity(110).rating(4.4).reviewCount(8300).soldCount(9500)
            .featured(false).bestSeller(false).newArrival(false).active(true)
            .coverImageUrl("https://covers.openlibrary.org/b/isbn/9780743273565-L.jpg").build());
    }

    private void seedUsers() {
        // Admin user
        userRepository.save(User.builder()
            .firstName("Admin").lastName("User")
            .email("admin@bookstore.com")
            .password(passwordEncoder.encode("admin123"))
            .role("ROLE_ADMIN").active(true).emailVerified(true).build());

        // Test customer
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
            .code("FLAT100").description("₹100 off on orders above ₹500")
            .discountType(Coupon.DiscountType.FIXED_AMOUNT).discountValue(new BigDecimal("100"))
            .minimumOrderAmount(new BigDecimal("500")).maximumDiscount(new BigDecimal("100"))
            .usageLimit(500).usedCount(0).active(true)
            .validFrom(LocalDateTime.now()).validUntil(LocalDateTime.now().plusMonths(6)).build());

        couponRepository.save(Coupon.builder()
            .code("BOOK50").description("₹50 off on any order")
            .discountType(Coupon.DiscountType.FIXED_AMOUNT).discountValue(new BigDecimal("50"))
            .minimumOrderAmount(new BigDecimal("200")).maximumDiscount(new BigDecimal("50"))
            .usageLimit(200).usedCount(0).active(true)
            .validFrom(LocalDateTime.now()).validUntil(LocalDateTime.now().plusMonths(3)).build());
    }
}
