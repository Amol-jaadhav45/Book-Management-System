package com.bookstore;

import com.bookstore.dsa.BookCatalogAlgorithms;
import com.bookstore.dsa.LruCache;
import com.bookstore.dao.BookJdbcDao;
import com.bookstore.dao.BookJdbcDao.PagedBooks;
import com.bookstore.dao.CouponJdbcDao;
import com.bookstore.dao.JdbcConnectionManager;
import com.bookstore.model.Book;
import com.bookstore.model.User;
import com.bookstore.service.BookService;
import com.bookstore.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class BookStoreApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookJdbcDao bookJdbcDao;

    @Autowired
    private CouponJdbcDao couponJdbcDao;

    @Autowired
    private BookService bookService;

    @Autowired
    private UserService userService;

    @Autowired
    private JdbcConnectionManager jdbcConnectionManager;

    @Test
    void pureJdbcDaoCrudAndCouponValidationWork() {
        assertThat(jdbcConnectionManager.isConnected()).isTrue();

        PagedBooks page = bookJdbcDao.findAllActive(0, 10, "bestseller");
        assertThat(page.content()).isNotEmpty();

        Book created = bookJdbcDao.insert(Book.builder()
                .title("Clean Architecture")
                .author("Robert C. Martin")
                .isbn("978-0134494166")
                .price(new BigDecimal("850.00"))
                .stockQuantity(25)
                .genre("Technology")
                .active(true)
                .build());
        assertThat(created.getId()).isNotNull();
        assertThat(bookService.findById(created.getId())).isPresent();

        Book restocked = bookService.restockBook(created.getId(), 10);
        assertThat(restocked.getStockQuantity()).isEqualTo(35);

        bookService.deleteBook(created.getId());
        assertThat(bookJdbcDao.search("Clean Architecture", 0, 10).content()).isEmpty();

        Map<String, Object> coupon = couponJdbcDao.validateCoupon("WELCOME20", new BigDecimal("500.00"));
        assertThat(coupon.get("valid")).isEqualTo(true);
        assertThat((BigDecimal) coupon.get("discount")).isGreaterThan(BigDecimal.ZERO);
    }

    @Test
    void dsaStructuresAndAlgorithmsWork() {
        LruCache<Integer, String> cache = new LruCache<>(2);
        cache.put(1, "A");
        cache.put(2, "B");
        assertThat(cache.get(1)).isEqualTo("A");
        cache.put(3, "C");
        assertThat(cache.get(2)).isNull();
        assertThat(cache.get(3)).isEqualTo("C");

        List<Book> auto = bookService.autocomplete("ato", 5);
        assertThat(auto).extracting(Book::getTitle).contains("Atomic Habits");

        List<Book> top2 = bookService.getTopK(2, "bestseller");
        assertThat(top2).hasSize(2);

        List<Book> inRange = BookCatalogAlgorithms.findInPriceRange(
                bookJdbcDao.findAllActiveSummary(),
                new BigDecimal("300"),
                new BigDecimal("500")
        );
        assertThat(inRange).isNotEmpty();

        List<Book> recs = bookService.getRecommendations(1L, 3);
        assertThat(recs).isNotEmpty();
    }

    @Test
    void restApiEndpointsAndSecurityWork() throws Exception {
        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Response-Time-Ms"))
                .andExpect(jsonPath("$.books").isArray());

        mockMvc.perform(get("/api/books/autocomplete?prefix=des"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Designing Data-Intensive Applications"));

        mockMvc.perform(get("/api/books/top-k?k=3&by=bestseller"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        mockMvc.perform(get("/api/books/1/recommendations?k=3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        mockMvc.perform(post("/api/coupons/validate")
                        .contentType("application/json")
                        .content("{\"code\":\"FLAT100\",\"subtotal\":600}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));

        mockMvc.perform(post("/api/admin/books")
                        .contentType("application/json")
                        .content("{\"title\":\"Blocked\",\"author\":\"Anon\",\"price\":100}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void idorOrderSecurityAndStockRestoreAccuracyWork() throws Exception {
        userService.register(User.builder()
                .firstName("Second")
                .lastName("User")
                .email("other@bookstore.com")
                .password("password123")
                .shippingAddress("42 Park Street, Mumbai")
                .build());

        // User 2 (rahul) owns order 1; another user must receive 403 Forbidden
        mockMvc.perform(get("/api/orders/1").with(user("rahul@gmail.com").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderNumber").value("ORD-TEST-1"));

        mockMvc.perform(get("/api/orders/1").with(user("other@bookstore.com").roles("USER")))
                .andExpect(status().isForbidden());

        // Verify checkout stock decrement + cancellation stock restoration
        int stockBefore = bookJdbcDao.findById(1L).orElseThrow().getStockQuantity();
        mockMvc.perform(post("/api/cart/add")
                        .with(user("rahul@gmail.com").roles("USER"))
                        .contentType("application/json")
                        .content("{\"bookId\":1,\"quantity\":2}"))
                .andExpect(status().isOk());

        MvcResult placed = mockMvc.perform(post("/api/orders/place")
                        .with(user("rahul@gmail.com").roles("USER"))
                        .contentType("application/json")
                        .content("{\"paymentMethod\":\"UPI\",\"shippingAddress\":\"221B MG Road, Pune\"}"))
                .andExpect(status().isOk())
                .andReturn();

        Matcher m = Pattern.compile("\"orderId\":(\\d+)").matcher(placed.getResponse().getContentAsString());
        assertThat(m.find()).isTrue();
        long newOrderId = Long.parseLong(m.group(1));
        assertThat(bookJdbcDao.findById(1L).orElseThrow().getStockQuantity()).isEqualTo(stockBefore - 2);

        mockMvc.perform(put("/api/orders/" + newOrderId + "/cancel")
                        .with(user("rahul@gmail.com").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(bookJdbcDao.findById(1L).orElseThrow().getStockQuantity()).isEqualTo(stockBefore);
    }

    @Test
    void aiAssistantAnswersBookAndSupportQueries() throws Exception {
        mockMvc.perform(post("/api/ai/chat")
                        .contentType("application/json")
                        .content("{\"message\":\"self-help books under 500\"}"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Response-Time-Ms"))
                .andExpect(jsonPath("$.intent").value("AI_BOOK_RECOMMENDATION"))
                .andExpect(jsonPath("$.books").isArray())
                .andExpect(jsonPath("$.books[0].title").isNotEmpty());

        mockMvc.perform(post("/api/ai/chat")
                        .contentType("application/json")
                        .content("{\"message\":\"What coupons are active?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("COUPON_SUPPORT"));
    }

    @Test
    void multiFactorAuthOtpAndFlipkartFeaturesWork() throws Exception {
        // 1. Pincode delivery check (Express metro 411001 vs invalid pincode)
        mockMvc.perform(get("/api/books/delivery-check?pincode=411001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceable").value(true))
                .andExpect(jsonPath("$.estimatedDays").value(2));

        mockMvc.perform(get("/api/books/delivery-check?pincode=123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.serviceable").value(false));

        // Pasted File Explorer ./images/ folder listing & serving check
        java.nio.file.Path tempImg = java.nio.file.Paths.get("images", "test-verify.svg");
        java.nio.file.Files.createDirectories(tempImg.getParent());
        java.nio.file.Files.writeString(tempImg, "<svg xmlns='http://www.w3.org/2000/svg' width='1' height='1'></svg>");
        try {
            mockMvc.perform(get("/api/books/local-images"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray());

            mockMvc.perform(get("/images/test-verify.svg"))
                    .andExpect(status().isOk());
        } finally {
            java.nio.file.Files.deleteIfExists(tempImg);
        }

        // 2. MFA login challenge for rahul@gmail.com (mfa_enabled = true):
        // Step 1 must NOT authenticate session until 6-digit OTP is verified
        MvcResult step1 = mockMvc.perform(post("/api/auth/login-json")
                        .contentType("application/json")
                        .content("{\"email\":\"rahul@gmail.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mfaRequired").value(true))
                .andExpect(jsonPath("$.challengeId").isNotEmpty())
                .andExpect(jsonPath("$.demoOtp").isNotEmpty())
                .andReturn();

        String step1Body = step1.getResponse().getContentAsString();
        Matcher cidMatcher = Pattern.compile("\"challengeId\":\"([^\"]+)\"").matcher(step1Body);
        Matcher otpMatcher = Pattern.compile("\"demoOtp\":\"(\\d{6})\"").matcher(step1Body);
        assertThat(cidMatcher.find()).isTrue();
        assertThat(otpMatcher.find()).isTrue();
        String cid = cidMatcher.group(1);
        String otp = otpMatcher.group(1);

        // Wrong OTP must fail
        mockMvc.perform(post("/api/auth/verify-mfa")
                        .contentType("application/json")
                        .content("{\"challengeId\":\"" + cid + "\",\"otp\":\"000000\"}"))
                .andExpect(status().isBadRequest());

        // Correct OTP authenticates the session
        mockMvc.perform(post("/api/auth/verify-mfa")
                        .contentType("application/json")
                        .content("{\"challengeId\":\"" + cid + "\",\"otp\":\"" + otp + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mfaRequired").value(false))
                .andExpect(jsonPath("$.email").value("rahul@gmail.com"));

        // 3. Return DELIVERED order #1 restores stock & marks REFUNDED
        int beforeReturnStock = bookJdbcDao.findById(1L).orElseThrow().getStockQuantity();
        mockMvc.perform(put("/api/orders/1/return").with(user("rahul@gmail.com").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETURNED"));
        assertThat(bookJdbcDao.findById(1L).orElseThrow().getStockQuantity()).isEqualTo(beforeReturnStock + 1);
    }
}
