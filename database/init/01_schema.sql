-- ============================================================================
-- BookStore DBMS - 01: Normalized MySQL 8.4 DDL (3NF / BCNF)
-- Tables, Primary/Foreign Keys, Unique/Check Constraints, B-Tree & FULLTEXT Indexes
-- ============================================================================

CREATE DATABASE IF NOT EXISTS bookstore_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE bookstore_db;

-- 1. USERS
CREATE TABLE IF NOT EXISTS users (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    first_name        VARCHAR(100) NOT NULL,
    last_name         VARCHAR(100) NOT NULL,
    email             VARCHAR(190) NOT NULL,
    password          VARCHAR(255) NOT NULL,
    phone             VARCHAR(30)  NULL,
    profile_image_url VARCHAR(500) NULL,
    role              VARCHAR(30)  NOT NULL DEFAULT 'ROLE_USER',
    active            TINYINT(1)   NOT NULL DEFAULT 1,
    email_verified    TINYINT(1)   NOT NULL DEFAULT 0,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_login        DATETIME     NULL,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT chk_users_role CHECK (role IN ('ROLE_USER', 'ROLE_ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_users_role ON users(role);

-- 2. ADDRESSES (1:N with users)
CREATE TABLE IF NOT EXISTS addresses (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id        BIGINT       NOT NULL,
    full_name      VARCHAR(150) NOT NULL,
    phone          VARCHAR(30)  NOT NULL,
    address_line1  VARCHAR(255) NOT NULL,
    address_line2  VARCHAR(255) NULL,
    city           VARCHAR(100) NOT NULL,
    state          VARCHAR(100) NOT NULL,
    pincode        VARCHAR(20)  NOT NULL,
    country        VARCHAR(80)  NOT NULL DEFAULT 'India',
    is_default     TINYINT(1)   NOT NULL DEFAULT 0,
    type           VARCHAR(20)  NOT NULL DEFAULT 'HOME',
    CONSTRAINT fk_addresses_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT chk_address_type CHECK (type IN ('HOME', 'WORK', 'OTHER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_addresses_user ON addresses(user_id);

-- 3. BOOKS (with B-Tree & FULLTEXT search index)
CREATE TABLE IF NOT EXISTS books (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    title            VARCHAR(255)   NOT NULL,
    author           VARCHAR(180)   NOT NULL,
    isbn             VARCHAR(40)    NULL,
    price            DECIMAL(10, 2) NOT NULL,
    discounted_price DECIMAL(10, 2) NULL,
    stock_quantity   INT            NOT NULL DEFAULT 0,
    description      TEXT           NULL,
    genre            VARCHAR(80)    NULL,
    language         VARCHAR(60)    NULL DEFAULT 'English',
    pages            INT            NULL,
    publisher        VARCHAR(150)   NULL,
    published_date   DATE           NULL,
    cover_image_url  VARCHAR(500)   NULL,
    rating           DOUBLE         NOT NULL DEFAULT 0.0,
    review_count     INT            NOT NULL DEFAULT 0,
    sold_count       INT            NOT NULL DEFAULT 0,
    featured         TINYINT(1)     NOT NULL DEFAULT 0,
    active           TINYINT(1)     NOT NULL DEFAULT 1,
    new_arrival      TINYINT(1)     NOT NULL DEFAULT 0,
    best_seller      TINYINT(1)     NOT NULL DEFAULT 0,
    created_at       DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_books_isbn UNIQUE (isbn),
    CONSTRAINT chk_books_price CHECK (price >= 0),
    CONSTRAINT chk_books_discount CHECK (discounted_price IS NULL OR discounted_price >= 0),
    CONSTRAINT chk_books_stock CHECK (stock_quantity >= 0),
    CONSTRAINT chk_books_rating CHECK (rating >= 0.0 AND rating <= 5.0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_books_genre_active ON books(genre, active);
CREATE INDEX idx_books_title ON books(title);
CREATE INDEX idx_books_author ON books(author);
CREATE INDEX idx_books_rating ON books(rating DESC);
CREATE INDEX idx_books_sold ON books(sold_count DESC);
CREATE FULLTEXT INDEX idx_books_fulltext ON books(title, author, description);

-- 4. CARTS (1:1 with users)
CREATE TABLE IF NOT EXISTS carts (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT   NOT NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_carts_user UNIQUE (user_id),
    CONSTRAINT fk_carts_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. CART_ITEMS (M:N bridge)
CREATE TABLE IF NOT EXISTS cart_items (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    cart_id  BIGINT NOT NULL,
    book_id  BIGINT NOT NULL,
    quantity INT    NOT NULL DEFAULT 1,
    CONSTRAINT uq_cart_book UNIQUE (cart_id, book_id),
    CONSTRAINT fk_cart_items_cart FOREIGN KEY (cart_id)
        REFERENCES carts(id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_cart_items_book FOREIGN KEY (book_id)
        REFERENCES books(id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT chk_cart_qty CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. COUPONS
CREATE TABLE IF NOT EXISTS coupons (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    code                 VARCHAR(50)    NOT NULL,
    description          VARCHAR(255)   NULL,
    discount_type        VARCHAR(20)    NOT NULL,
    discount_value       DECIMAL(10, 2) NOT NULL,
    minimum_order_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    maximum_discount     DECIMAL(10, 2) NULL,
    usage_limit          INT            NOT NULL DEFAULT 100,
    used_count           INT            NOT NULL DEFAULT 0,
    per_user_limit       INT            NOT NULL DEFAULT 1,
    active               TINYINT(1)     NOT NULL DEFAULT 1,
    valid_from           DATETIME       NULL,
    valid_until          DATETIME       NULL,
    created_at           DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_coupons_code UNIQUE (code),
    CONSTRAINT chk_coupon_type CHECK (discount_type IN ('PERCENTAGE', 'FIXED_AMOUNT')),
    CONSTRAINT chk_coupon_value CHECK (discount_value > 0),
    CONSTRAINT chk_coupon_usage CHECK (used_count >= 0 AND usage_limit > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. ORDERS (1:N with users)
CREATE TABLE IF NOT EXISTS orders (
    id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_number           VARCHAR(64)    NOT NULL,
    user_id                BIGINT         NOT NULL,
    address_id             BIGINT         NULL,
    subtotal               DECIMAL(10, 2) NOT NULL,
    shipping_charge        DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    tax_amount             DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    discount_amount        DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    total_amount           DECIMAL(10, 2) NOT NULL,
    status                 VARCHAR(30)    NOT NULL DEFAULT 'PENDING',
    payment_method         VARCHAR(30)    NULL,
    payment_status         VARCHAR(30)    NOT NULL DEFAULT 'PENDING',
    payment_transaction_id VARCHAR(120)   NULL,
    coupon_code            VARCHAR(50)    NULL,
    notes                  VARCHAR(500)   NULL,
    estimated_delivery     DATETIME       NULL,
    ordered_at             DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at             DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    delivered_at           DATETIME       NULL,
    CONSTRAINT uq_orders_number UNIQUE (order_number),
    CONSTRAINT fk_orders_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_orders_address FOREIGN KEY (address_id)
        REFERENCES addresses(id) ON DELETE SET NULL ON UPDATE CASCADE,
    CONSTRAINT chk_order_status CHECK (status IN ('PENDING', 'CONFIRMED', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELLED', 'RETURNED')),
    CONSTRAINT chk_payment_status CHECK (payment_status IN ('PENDING', 'PAID', 'FAILED', 'REFUNDED')),
    CONSTRAINT chk_order_total CHECK (total_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_orders_user_date ON orders(user_id, ordered_at DESC);
CREATE INDEX idx_orders_status_date ON orders(status, ordered_at DESC);

-- 8. ORDER_ITEMS (1:N with orders and books)
CREATE TABLE IF NOT EXISTS order_items (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id         BIGINT         NOT NULL,
    book_id          BIGINT         NOT NULL,
    quantity         INT            NOT NULL,
    unit_price       DECIMAL(10, 2) NOT NULL,
    discounted_price DECIMAL(10, 2) NULL,
    total_price      DECIMAL(10, 2) NOT NULL,
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id)
        REFERENCES orders(id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_order_items_book FOREIGN KEY (book_id)
        REFERENCES books(id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_order_item_qty CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_order_items_book ON order_items(book_id);

-- 9. REVIEWS
CREATE TABLE IF NOT EXISTS reviews (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id       BIGINT       NOT NULL,
    book_id       BIGINT       NOT NULL,
    rating        INT          NOT NULL,
    title         VARCHAR(200) NOT NULL,
    comment       TEXT         NULL,
    verified      TINYINT(1)   NOT NULL DEFAULT 0,
    helpful_count INT          NOT NULL DEFAULT 0,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_reviews_user_book UNIQUE (user_id, book_id),
    CONSTRAINT fk_reviews_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_reviews_book FOREIGN KEY (book_id)
        REFERENCES books(id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT chk_review_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 10. USER_WISHLIST (M:N)
CREATE TABLE IF NOT EXISTS user_wishlist (
    user_id  BIGINT   NOT NULL,
    book_id  BIGINT   NOT NULL,
    added_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, book_id),
    CONSTRAINT fk_wishlist_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_wishlist_book FOREIGN KEY (book_id)
        REFERENCES books(id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 11. INVENTORY_AUDIT_LOG (Populated by trg_books_stock_audit)
CREATE TABLE IF NOT EXISTS inventory_audit_log (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    book_id        BIGINT       NOT NULL,
    book_title     VARCHAR(255) NOT NULL,
    previous_stock INT          NOT NULL,
    new_stock      INT          NOT NULL,
    delta          INT          NOT NULL,
    change_source  VARCHAR(80)  NOT NULL DEFAULT 'TRIGGER_STOCK_UPDATE',
    changed_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_book FOREIGN KEY (book_id)
        REFERENCES books(id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_audit_book_time ON inventory_audit_log(book_id, changed_at DESC);

-- 12. ORDER_STATUS_AUDIT (Populated by trg_orders_status_audit)
CREATE TABLE IF NOT EXISTS order_status_audit (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id     BIGINT      NOT NULL,
    order_number VARCHAR(64) NOT NULL,
    old_status   VARCHAR(30) NOT NULL,
    new_status   VARCHAR(30) NOT NULL,
    changed_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_order_audit_order FOREIGN KEY (order_id)
        REFERENCES orders(id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 13. REORDER_ALERTS (Populated by CURSOR Stored Procedure sp_generate_reorder_alerts)
CREATE TABLE IF NOT EXISTS reorder_alerts (
    book_id        BIGINT       PRIMARY KEY,
    title          VARCHAR(255) NOT NULL,
    stock_quantity INT          NOT NULL,
    sold_count     INT          NOT NULL,
    severity       VARCHAR(20)  NOT NULL,
    recommended_qty INT         NOT NULL,
    generated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reorder_book FOREIGN KEY (book_id)
        REFERENCES books(id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT chk_reorder_severity CHECK (severity IN ('CRITICAL', 'LOW', 'REORDER_SOON'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
