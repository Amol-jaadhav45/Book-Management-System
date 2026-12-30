# 📚 BookStore — E-Commerce Book Management System

<p align="center">
  <img src="https://img.shields.io/badge/Java-17%2B%20(Pure%20JDBC)-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java Pure JDBC"/>
  <img src="https://img.shields.io/badge/Spring_Boot-3.3.5-6DB33F?style=for-the-badge&logo=springboot&logoColor=white" alt="Spring Boot"/>
  <img src="https://img.shields.io/badge/MySQL-8.4%20(Docker)-4479A1?style=for-the-badge&logo=mysql&logoColor=white" alt="MySQL"/>
  <img src="https://img.shields.io/badge/Security-BCrypt_%2B_MFA_OTP-DC2626?style=for-the-badge" alt="Security MFA"/>
  <img src="https://img.shields.io/badge/DSA-LRU_%7C_Trie_%7C_Heap_%7C_Graph-7C3AED?style=for-the-badge" alt="DSA"/>
  <img src="https://img.shields.io/badge/AI-BookAI_Assistant-10B981?style=for-the-badge" alt="AI Support"/>
  <img src="https://img.shields.io/badge/Frontend-HTML5_%26_CSS3-E34F26?style=for-the-badge&logo=html5&logoColor=white" alt="Frontend"/>
</p>

A clean, modular **Online BookStore & Inventory E-Commerce Web Application** built with **HTML5, CSS3 & Vanilla JavaScript**, a **lean Java Spring Boot (Pure JDBC, zero Hibernate/ORM overhead)** backend, and **MySQL 8.4 (Docker)**. Designed with readable, beginner-friendly code while implementing real **Multi-Factor Authentication (MFA)**, **Flipkart-style shopping features**, **DSA performance optimization**, **AI shopping support**, and **strict security & inventory accuracy**.

---

## 📑 Table of Contents

- [📸 Screenshots](#-screenshots)
- [🏛️ System Architecture](#-system-architecture)
- [✨ Core E-Commerce & Flipkart Features](#-core-e-commerce--flipkart-features)
- [🛡️ Security & Multi-Factor Authentication (MFA)](#-security--multi-factor-authentication-mfa)
- [🤖 AI Shopping Assistant (`BookAI`)](#-ai-shopping-assistant-bookai)
- [⚡ DSA Structures, Complexity & Response Time](#-dsa-structures-complexity--response-time)
- [🗄️ Database Schema (9 Core Tables)](#-database-schema-9-core-tables)
- [📂 Project Structure](#-project-structure)
- [🚀 Prerequisites & How to Run](#-prerequisites--how-to-run)
- [🔑 Demo Accounts & Coupons](#-demo-accounts--coupons)
- [📡 REST API Reference](#-rest-api-reference)
- [🧪 Automated Tests](#-automated-tests)

---

## 📸 Screenshots

| Storefront Home & BookAI | Catalog Filters & Bestsellers |
| :---: | :---: |
| ![Home Page](./images/home%20page.png) | ![Shop Page](./images/shoping%20page.png) |

| Shopping Cart | Wishlist | 2-Step MFA Login |
| :---: | :---: | :---: |
| ![Shopping Cart](./images/cart%20page.png) | ![Wishlist](./images/whishlist%20page.png) | ![Login Page](./images/login%20page.png) |

---

## 🏛️ System Architecture

```text
┌────────────────────────────────────────────────────────────────────────────┐
│             FRONTEND (HTML5 + CSS3 + Vanilla Fetch JS)                     │
│  index.html • shop.html • book-detail.html • cart.html • orders.html       │
│  wishlist.html • profile.html • login.html • register.html • admin.html    │
│  + Floating BookAI Support Widget & Debounced Trie Search Autocomplete     │
└────────────────────────────────────┬───────────────────────────────────────┘
                                     │ HTTP / JSON (:8080) + X-Response-Time-Ms
                                     ▼
┌────────────────────────────────────────────────────────────────────────────┐
│        SECURITY & PERFORMANCE LAYER (Spring Security + Servlet Filter)     │
│  • RateLimitAndTimingFilter (Sliding Window IP Rate Limit + Response Timer)│
│  • Spring Security RBAC, BCrypt Hashing, Session Cookies & Localhost CORS  │
│  • Gzip Response Compression (server.compression.enabled=true)             │
└────────────────────────────────────┬───────────────────────────────────────┘
                                     ▼
┌────────────────────────────────────────────────────────────────────────────┐
│               CONTROLLERS, SERVICES, DSA & AI LAYER (Java 17+)             │
│  • Controllers: Book, Cart, Order, Wishlist, Review, Coupon, Auth,         │
│                 Admin, AiAssistant                                         │
│  • Services:    BookService (In-Memory Cache + DSA), OrderService,         │
│                 CartService, UserService, MfaOtpService, AiAssistantService│
│  • Pure JDBC DAOs (HikariCP Pool + Parameterized PreparedStatements)       │
└────────────────────────────────────┬───────────────────────────────────────┘
                                     │ jdbc:mysql://localhost:3306
                                     ▼
┌────────────────────────────────────────────────────────────────────────────┐
│               MYSQL 8.4 DATABASE (Docker: bookstore-mysql)                 │
│   users • books • carts • cart_items • coupons • orders • order_items      │
│   reviews • user_wishlist                                                  │
└────────────────────────────────────────────────────────────────────────────┘
```

See [docs/ARCHITECTURE_AND_DSA.md](./docs/ARCHITECTURE_AND_DSA.md) for deeper notes on complexity, security, and algorithms.

---

## ✨ Core E-Commerce & Flipkart Features

- **Modern Book Catalog ([index.html](./src/main/resources/static/index.html), [shop.html](./src/main/resources/static/shop.html)):** Browse featured reads, bestsellers, and new arrivals; filter by genre, price range, minimum rating, stock status, or sale items; paginate and sort catalog results cleanly.
- **Book Details & Flipkart Tools ([book-detail.html](./src/main/resources/static/book-detail.html)):**
  - **Discount & Savings Badge:** Shows original price, `% OFF`, and exact savings (`Save ₹...`).
  - **⚡ Buy Now:** Adds selected quantity and opens checkout immediately.
  - **📍 Pincode Delivery Checker:** Validates 6-digit Indian pincodes and estimates **Express Metro Delivery (2 days)** vs **Standard Delivery (5 days)** + Cash on Delivery availability.
  - **👍 Helpful Review Votes:** Authenticated shoppers can upvote helpful customer reviews.
  - **🕒 Recently Viewed Books:** Tracks up to 5 recently opened books on the homepage and detail pages.
- **Cart, Save for Later & Checkout ([cart.html](./src/main/resources/static/cart.html), [wishlist.html](./src/main/resources/static/wishlist.html)):**
  - Persistent MySQL cart (`carts` / `cart_items`) and wishlist (`user_wishlist`), with automatic guest-to-MySQL wishlist merge on login.
  - **🔖 Save for Later:** One-click move between Cart and Wishlist inside `cart.html`.
  - Pre-filled `shipping_address`, server-side shipping (`FREE` at `₹499+`, else `₹49`), `5%` GST, and coupon calculation.
- **Order Tracking, Returns & Invoices ([orders.html](./src/main/resources/static/orders.html)):**
  - **4-Step Progress Tracker:** `Confirmed → Processing → Shipped → Delivered`.
  - **Atomic Cancel & ↩ 7-Day Return:** Cancelling (`PENDING`/`CONFIRMED`/`PROCESSING`) or returning (`DELIVERED`) updates order/payment state and **restores `books.stock_quantity`** inside a transaction.
  - **📄 Invoice:** Opens a printable order tax invoice in a clean popup.
- **Admin Dashboard ([admin.html](./src/main/resources/static/admin.html)):** Add, edit, `+10 Stock` restock, and remove books; view customer orders and advance order statuses (`ROLE_ADMIN` required).

---

## 🛡️ Security & Multi-Factor Authentication (MFA)

- **2-Step Multi-Factor Authentication ([MfaOtpService.java](./src/main/java/com/bookstore/service/MfaOtpService.java), [AuthController.java](./src/main/java/com/bookstore/controller/AuthController.java)):**
  1. **Step 1 (`POST /api/auth/login-json`):** Validates email + BCrypt password. If MFA is enabled (`users.mfa_enabled = 1`), generates a 6-digit OTP using `SecureRandom` (`5-minute` expiry, max `5` wrong tries) without creating an authenticated session.
  2. **Step 2 (`POST /api/auth/verify-mfa`):** Validates `(challengeId, otp)` and issues the Spring Security session cookie (`JSESSIONID`). For local offline evaluation without SMTP, the login UI shows the generated demo OTP code cleanly.
  - Users can opt in/out on [register.html](./src/main/resources/static/register.html) and toggle MFA anytime in [profile.html](./src/main/resources/static/profile.html).
- **Web & Data Security:**
  - **SQL Injection Prevention:** 100% parameterized `PreparedStatement` queries across every JDBC DAO.
  - **Order Ownership (IDOR Protection):** [OrderController.java](./src/main/java/com/bookstore/controller/OrderController.java) verifies `userId` (or `ROLE_ADMIN`) before returning, cancelling, or returning an order (`403 Forbidden` otherwise).
  - **Rate Limiting:** [RateLimitAndTimingFilter.java](./src/main/java/com/bookstore/filter/RateLimitAndTimingFilter.java) enforces per-IP sliding windows on auth routes (`20 req/min`) and AI chat (`30 req/min`), returning `429 Too Many Requests`.
  - **Password & XSS Safety:** Passwords use `BCryptPasswordEncoder` with `@JsonIgnore` on [User.java](./src/main/java/com/bookstore/model/User.java); UI text uses `escapeHtml(...)`; CORS is scoped to `http://localhost:*` and `http://127.0.0.1:*`.

---

## 🤖 AI Shopping Assistant (`BookAI`)

- Accessible from a floating **Ask BookAI** button across storefront pages ([app.js](./src/main/resources/static/js/app.js)) backed by [AiAssistantService.java](./src/main/java/com/bookstore/service/AiAssistantService.java) (`POST /api/ai/chat`):
  - **Book Recommendations:** Extracts optional price budgets (`"under 450"`, `"below 500"`), removes stopwords, and ranks catalog books using **Term-Frequency Cosine Similarity** + rating/bestseller boost inside a `Min-Heap`.
  - **Store Support Intents:** Answers questions about active coupon codes, shipping charges/ETA, and cancellation/return policies directly from live store state.

---

## ⚡ DSA Structures, Complexity & Response Time

| Component | Purpose | Time Complexity | Space Bound | Source |
| :--- | :--- | :--- | :--- | :--- |
| **Bounded LRU Cache** | `O(1)` book detail caching (`HashMap` + Doubly Linked List) | `O(1)` get/put/evict | Max `64` books | [LruCache.java](./src/main/java/com/bookstore/dsa/LruCache.java) |
| **Prefix Trie** | Instant search bar prefix autocomplete (`?prefix=`) | `O(L + R)` | Active catalog tokens | [BookSearchTrie.java](./src/main/java/com/bookstore/dsa/BookSearchTrie.java) |
| **Min-Heap (`PriorityQueue`)** | Top-K bestsellers, top-rated & low-stock items | `O(N log K)` | `O(K)` | [BookCatalogAlgorithms.java](./src/main/java/com/bookstore/dsa/BookCatalogAlgorithms.java) |
| **Merge Sort + Binary Search** | Stable sorting & fast price-range filtering (`?min=&max=`) | `O(N log N)` / `O(log N + R)` | `O(N)` / `O(1)` | [BookCatalogAlgorithms.java](./src/main/java/com/bookstore/dsa/BookCatalogAlgorithms.java) |
| **Weighted Graph + 2-Hop BFS** | "Readers Also Enjoyed" recommendations (genre, author, co-purchases) | `O(V + E + K log K)` | `O(V + E)` | [BookRecommendationGraph.java](./src/main/java/com/bookstore/dsa/BookRecommendationGraph.java) |
| **Sliding Window (`ArrayDeque`)** | Per-IP brute-force & spam rate limiting | `O(1)` amortized | Max `256` tracked keys | [RateLimitAndTimingFilter.java](./src/main/java/com/bookstore/filter/RateLimitAndTimingFilter.java) |
| **Pincode Prefix Set** | Express metro vs standard delivery zone check | `O(1)` lookup | `9` metro prefixes | [BookController.java](./src/main/java/com/bookstore/controller/BookController.java) |

Every HTTP response also includes an **`X-Response-Time-Ms`** header ([ResponseTimeAdvice.java](./src/main/java/com/bookstore/filter/ResponseTimeAdvice.java)), homepage collections are cached in [BookService.java](./src/main/java/com/bookstore/service/BookService.java), and responses are Gzip-compressed.

---

## 🗄️ Database Schema (9 Core Tables)

Defined in [database/init/01_schema.sql](./database/init/01_schema.sql) and seeded by [database/init/02_seed.sql](./database/init/02_seed.sql):

1. `users` — customer/admin credentials, phone, `shipping_address`, `role`, `mfa_enabled`, `last_login`
2. `books` — title, author, ISBN, prices, stock, genre, ratings, flags (`featured`, `new_arrival`, `best_seller`, `active`), B-Tree & `FULLTEXT` indexes
3. `carts` — 1:1 cart per user
4. `cart_items` — book items & quantities inside carts
5. `coupons` — percentage/fixed promo rules, min order & usage limits
6. `orders` — order totals, tax, shipping, discount, `shipping_address`, payment & delivery status
7. `order_items` — unit prices and quantities per order
8. `reviews` — unique `(user_id, book_id)` ratings, comments, and `helpful_count`
9. `user_wishlist` — M:N saved books bridge per user

---

## 📂 Project Structure

```text
book-management-system/
├── .editorconfig
├── .env.example
├── .gitignore
├── docker-compose.yml                              # Docker MySQL 8.4 service (:3306)
├── images/                                         # Storefront screenshots & pasted book images
│   ├── home page.png
│   ├── shoping page.png
│   ├── cart page.png
│   ├── whishlist page.png
│   └── login page.png
├── mvnw.cmd / pom.xml                              # Maven wrapper & lean Spring Boot build (-Xms64m -Xmx256m)
├── START.bat                                       # One-click Windows launcher (MySQL + Spring Boot)
├── README.md
├── docs/
│   └── ARCHITECTURE_AND_DSA.md                     # Architecture, DSA & Security reference
├── database/
│   └── init/
│       ├── 01_schema.sql                           # 9 MySQL tables + indexes + constraints
│       └── 02_seed.sql                             # Demo users, 13 books, 3 coupons, 2 orders, reviews
└── src/
    ├── main/
    │   ├── java/com/bookstore/
    │   │   ├── BookStoreApplication.java           # Spring Boot entry point
    │   │   ├── config/
    │   │   │   ├── CustomUserDetailsService.java   # JDBC user loader for Spring Security
    │   │   │   ├── SecurityConfig.java             # RBAC, BCrypt, localhost CORS, 401/form security
    │   │   │   └── WebConfig.java                  # Serves root ./images/** live at /images/**
    │   │   ├── controller/
    │   │   │   ├── AdminController.java            # Admin book & order management (/api/admin)
    │   │   │   ├── AiAssistantController.java      # BookAI chat (/api/ai/chat)
    │   │   │   ├── AuthController.java             # Register, login, MFA OTP, profile, password
    │   │   │   ├── BookController.java             # Catalog, search, filter, DSA routes, pincode check
    │   │   │   ├── CartController.java             # Cart CRUD (/api/cart)
    │   │   │   ├── CouponController.java           # Coupons & validation (/api/coupons)
    │   │   │   ├── OrderController.java            # Checkout, tracking, cancel & return (/api/orders)
    │   │   │   ├── ReviewController.java           # Book reviews & helpful votes
    │   │   │   └── WishlistController.java         # MySQL wishlist toggle & list (/api/wishlist)
    │   │   ├── dao/
    │   │   │   ├── BookJdbcDao.java                # Pure JDBC Book catalog & search queries
    │   │   │   ├── CartJdbcDao.java                # Pure JDBC Cart & CartItems persistence
    │   │   │   ├── CouponJdbcDao.java              # Pure JDBC Coupon validation
    │   │   │   ├── JdbcConnectionManager.java      # Central HikariCP DataSource wrapper
    │   │   │   ├── OrderJdbcDao.java               # Pure JDBC transactional Orders, Cancel & Return
    │   │   │   ├── ReviewJdbcDao.java              # Pure JDBC Reviews & helpful vote counter
    │   │   │   └── UserJdbcDao.java                # Pure JDBC Users, MFA & Wishlist persistence
    │   │   ├── dsa/
    │   │   │   ├── BookCatalogAlgorithms.java      # Min-Heap Top-K, Merge Sort, Binary Search
    │   │   │   ├── BookRecommendationGraph.java    # Weighted Graph + 2-hop BFS recommendations
    │   │   │   ├── BookSearchTrie.java             # Prefix Trie autocomplete
    │   │   │   └── LruCache.java                   # Bounded O(1) LRU Cache
    │   │   ├── exception/
    │   │   │   └── GlobalExceptionHandler.java     # Clean JSON REST error handling
    │   │   ├── filter/
    │   │   │   ├── RateLimitAndTimingFilter.java   # Sliding-window IP rate limit + X-Response-Time-Ms
    │   │   │   └── ResponseTimeAdvice.java         # Attaches X-Response-Time-Ms before JSON commit
    │   │   ├── model/                              # Book, Cart, CartItem, Coupon, Order, OrderItem, Review, User
    │   │   └── service/                            # AiAssistantService, BookService, CartService, MfaOtpService, OrderService, UserService
    │   └── resources/
    │       ├── application.properties
    │       ├── application-mysql.properties
    │       ├── application-h2.properties
    │       └── static/
    │           ├── index.html, shop.html, book-detail.html, cart.html
    │           ├── orders.html, wishlist.html, profile.html, login.html, register.html, admin.html
    │           ├── css/style.css
    │           └── js/app.js
    └── test/
        ├── java/com/bookstore/BookStoreApplicationTests.java
        └── resources/
            ├── schema-h2.sql
            └── data-h2.sql
```

---

## 🚀 Prerequisites & How to Run

### Prerequisites
- **Java 17+** (tested with JDK 26 / Java 17 release target)
- **Maven 3.9+** (or use included `mvnw.cmd`)
- **Docker Desktop** (for MySQL 8.4)

### Option 1: One-Click Launcher (Windows)
1. Start **Docker Desktop**.
2. Double-click [START.bat](./START.bat).
3. Wait until `BookStore Application Started!` appears, then open:
   - **Customer Storefront:** http://localhost:8080
   - **Admin Dashboard:** http://localhost:8080/admin.html

### Adding Local Book Images (From File Explorer)
1. Open the root **`images/`** folder in your File Explorer.
2. Paste any `.jpg`, `.jpeg`, `.png`, `.webp`, `.gif`, or `.svg` file directly inside (e.g., `my-book.jpg`).
3. It is immediately live at `http://localhost:8080/images/my-book.jpg` (no rebuild required) and appears automatically in **Admin Dashboard → Add/Edit Book → Cover Image picker**.

### Option 2: Manual Terminal Commands
```powershell
# 1. Start MySQL 8.4 container and wait until healthy
docker compose up -d --wait

# 2. Build and run Spring Boot application
.\mvnw.cmd spring-boot:run
```

*(To reset MySQL seed data cleanly at any time, run `docker compose down -v; docker compose up -d --wait`.)*

---

## 🔑 Demo Accounts & Coupons

| Role | Email | Password | Login Mode |
| :--- | :--- | :--- | :--- |
| **Customer** | `rahul@gmail.com` | `password123` | **2-Step MFA Enabled** (shows 6-digit OTP challenge) |
| **Admin** | `admin@bookstore.com` | `admin123` | Direct password login |

**Available Checkout Coupons:**
- `WELCOME20` — 20% off (min order ₹300, max discount ₹200)
- `FLAT100` — ₹100 off (min order ₹500)
- `BOOK50` — ₹50 off (min order ₹200)

---

## 📡 REST API Reference

| Module | Key Endpoints |
| :--- | :--- |
| **Auth & MFA** | `POST /api/auth/register`, `POST /api/auth/login-json`, `POST /api/auth/verify-mfa`, `POST /api/auth/resend-mfa`, `GET /api/auth/me`, `PUT /api/auth/profile`, `PUT /api/auth/mfa`, `PUT /api/auth/change-password`, `POST /api/auth/logout` |
| **Books & DSA** | `GET /api/books`, `GET /api/books/{id}`, `GET /api/books/search`, `GET /api/books/filter`, `GET /api/books/featured`, `GET /api/books/new-arrivals`, `GET /api/books/bestsellers`, `GET /api/books/top-rated`, `GET /api/books/genres`, `GET /api/books/autocomplete`, `GET /api/books/top-k`, `GET /api/books/price-range`, `GET /api/books/{id}/recommendations`, `GET /api/books/delivery-check` |
| **Cart & Wishlist** | `GET /api/cart`, `POST /api/cart/add`, `PUT /api/cart/update`, `DELETE /api/cart/remove/{bookId}`, `DELETE /api/cart/clear`, `GET /api/wishlist`, `POST /api/wishlist/toggle/{bookId}` |
| **Orders & Coupons** | `POST /api/orders/place`, `GET /api/orders/my-orders`, `GET /api/orders/{id}`, `GET /api/orders/number/{orderNumber}`, `PUT /api/orders/{id}/cancel`, `PUT /api/orders/{id}/return`, `GET /api/coupons`, `POST /api/coupons/validate` |
| **Reviews & AI** | `GET /api/books/{bookId}/reviews`, `POST /api/books/{bookId}/reviews`, `POST /api/books/{bookId}/reviews/{reviewId}/helpful`, `POST /api/ai/chat` |
| **Admin (`ROLE_ADMIN`)** | `POST /api/admin/books`, `PUT /api/admin/books/{id}`, `DELETE /api/admin/books/{id}`, `POST /api/admin/books/{id}/restock`, `GET /api/admin/orders`, `PUT /api/admin/orders/{id}/status` |

---

## 🧪 Automated Tests

Runs JUnit 5 + Spring Boot + H2 in-memory tests in [BookStoreApplicationTests.java](./src/test/java/com/bookstore/BookStoreApplicationTests.java) covering Pure JDBC CRUD, Coupon validation, LRU/Trie/Heap/MergeSort/BinarySearch/Graph DSA, IDOR order protection, stock decrement/restore accuracy, `BookAI`, Pincode delivery checks, and 2-step MFA OTP verification:

```powershell
.\mvnw.cmd test
```
