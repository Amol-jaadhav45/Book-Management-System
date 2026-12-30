# BookStore — Architecture, DSA, Security & AI Guide (2nd-Year Reference)

## 1. Layered Architecture

```text
Browser (HTML5 + CSS3 + Vanilla JS + BookAI Widget)
   │  HTTP JSON + Session Cookie (:8080) + X-Response-Time-Ms
   ▼
RateLimitAndTimingFilter (Sliding Window Deque Rate Limit + Response Timer)
   ▼
Spring Security (RBAC, BCrypt, localhost CORS, 401/403 API protection)
   ▼
Controllers (/api/books, /api/cart, /api/orders, /api/auth, /api/ai, /api/admin)
   ▼
Services (BookService Caching + DSA + MfaOtpService + AiAssistantService)
   ▼
Pure JDBC DAOs (HikariCP Pool + Parameterized PreparedStatements + Manual Transactions)
   ▼
MySQL 8.4 (9 Normalized Tables on :3306)
```

---

## 2. DSA Complexity Summary

| Data Structure / Algorithm | Purpose | Time Complexity | Space Bound | File |
|---|---|---|---|---|
| **Bounded LRU Cache** (`HashMap` + Doubly Linked List) | `O(1)` book detail caching | `O(1)` get/put/evict | Max `64` items | [LruCache.java](../src/main/java/com/bookstore/dsa/LruCache.java) |
| **Prefix Trie** | Instant search bar autocomplete (`?prefix=`) | `O(L + R)` | Active titles/authors | [BookSearchTrie.java](../src/main/java/com/bookstore/dsa/BookSearchTrie.java) |
| **Min-Heap (`PriorityQueue`)** | Top-K bestsellers, top-rated & low-stock items | `O(N log K)` | `O(K)` | [BookCatalogAlgorithms.java](../src/main/java/com/bookstore/dsa/BookCatalogAlgorithms.java) |
| **Merge Sort + Binary Search** | Stable sorting & price-range filtering (`?min=&max=`) | `O(N log N)` / `O(log N + R)` | `O(N)` / `O(1)` | [BookCatalogAlgorithms.java](../src/main/java/com/bookstore/dsa/BookCatalogAlgorithms.java) |
| **Weighted Graph + 2-Hop BFS** | Related book recommendations | `O(V + E + K log K)` | `O(V + E)` | [BookRecommendationGraph.java](../src/main/java/com/bookstore/dsa/BookRecommendationGraph.java) |
| **Sliding Window (`ArrayDeque`)** | Per-IP auth & AI rate limiting | `O(1)` amortized | Bounded `256` keys | [RateLimitAndTimingFilter.java](../src/main/java/com/bookstore/filter/RateLimitAndTimingFilter.java) |

---

## 3. Security, MFA & Data Accuracy Controls

- **Multi-Factor Authentication (MFA):** [MfaOtpService.java](../src/main/java/com/bookstore/service/MfaOtpService.java) creates `SecureRandom` 6-digit OTP challenges (`5-minute` TTL, max `5` wrong attempts) verified through `POST /api/auth/verify-mfa` before creating the Spring Security session.
- **No SQL Injection:** 100% parameterized `PreparedStatement` queries across all JDBC DAOs.
- **No Password Leaks:** Passwords use `BCryptPasswordEncoder` and `@JsonIgnore` on [User.java](../src/main/java/com/bookstore/model/User.java).
- **Order Ownership (IDOR Prevention):** Users can only inspect, cancel, or return their own orders ([OrderController.java](../src/main/java/com/bookstore/controller/OrderController.java)).
- **Atomic Checkout, Cancel & Return Stock Restoration:** Placing an order locks stock rows (`FOR UPDATE`), deducts stock, and clears the cart atomically; cancelling or returning an eligible order restores `books.stock_quantity` atomically ([OrderJdbcDao.java](../src/main/java/com/bookstore/dao/OrderJdbcDao.java)).
- **XSS Protection:** User-supplied text is escaped via `escapeHtml(...)` in [app.js](../src/main/resources/static/js/app.js) and [cart.html](../src/main/resources/static/cart.html).

---

## 4. AI Support (`BookAI`)

[AiAssistantService.java](../src/main/java/com/bookstore/service/AiAssistantService.java) parses natural-language queries, detects support intents (coupons, shipping, returns), extracts optional price budgets (`"under 450"`), and scores every book with **Term-Frequency Cosine Similarity** + rating/bestseller boost inside a `Min-Heap`.
