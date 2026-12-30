-- ============================================================================
-- BookStore DBMS - 02: Functions, Views (Window/CTE), Triggers, Stored Procs & Cursors
-- ============================================================================
USE bookstore_db;

DELIMITER $$

-- ----------------------------------------------------------------------------
-- USER-DEFINED FUNCTIONS (UDF)
-- ----------------------------------------------------------------------------
DROP FUNCTION IF EXISTS fn_effective_price$$
CREATE FUNCTION fn_effective_price(
    p_price DECIMAL(10, 2),
    p_discounted_price DECIMAL(10, 2)
)
RETURNS DECIMAL(10, 2)
DETERMINISTIC
BEGIN
    IF p_discounted_price IS NOT NULL AND p_discounted_price > 0 THEN
        RETURN p_discounted_price;
    END IF;
    RETURN p_price;
END$$

DROP FUNCTION IF EXISTS fn_customer_tier$$
CREATE FUNCTION fn_customer_tier(p_user_id BIGINT)
RETURNS VARCHAR(20)
READS SQL DATA
BEGIN
    DECLARE v_spend DECIMAL(12, 2) DEFAULT 0.00;
    SELECT COALESCE(SUM(total_amount), 0.00)
      INTO v_spend
      FROM orders
     WHERE user_id = p_user_id AND status <> 'CANCELLED';

    IF v_spend >= 5000 THEN
        RETURN 'PLATINUM';
    ELSEIF v_spend >= 1500 THEN
        RETURN 'GOLD';
    ELSEIF v_spend >= 500 THEN
        RETURN 'SILVER';
    ELSE
        RETURN 'BRONZE';
    END IF;
END$$

DELIMITER ;

-- ----------------------------------------------------------------------------
-- SQL VIEWS (Joins, Aggregations, Window Functions, CTEs)
-- ----------------------------------------------------------------------------
CREATE OR REPLACE VIEW vw_book_catalog_summary AS
SELECT
    b.id,
    b.title,
    b.author,
    b.isbn,
    b.genre,
    b.language,
    b.publisher,
    b.price,
    b.discounted_price,
    fn_effective_price(b.price, b.discounted_price) AS effective_price,
    CASE
        WHEN b.discounted_price IS NOT NULL AND b.discounted_price > 0 AND b.price > 0
            THEN ROUND(((b.price - b.discounted_price) / b.price) * 100, 0)
        ELSE 0
    END AS discount_percentage,
    b.stock_quantity,
    CASE
        WHEN b.stock_quantity = 0 THEN 'OUT_OF_STOCK'
        WHEN b.stock_quantity <= 20 THEN 'LOW_STOCK'
        ELSE 'IN_STOCK'
    END AS stock_status,
    b.rating,
    b.review_count,
    b.sold_count,
    b.featured,
    b.best_seller,
    b.new_arrival,
    b.active,
    b.cover_image_url
FROM books b
WHERE b.active = 1;

CREATE OR REPLACE VIEW vw_order_details AS
SELECT
    o.id AS order_id,
    o.order_number,
    o.user_id,
    CONCAT(u.first_name, ' ', u.last_name) AS customer_name,
    u.email AS customer_email,
    o.subtotal,
    o.shipping_charge,
    o.tax_amount,
    o.discount_amount,
    o.total_amount,
    o.status,
    o.payment_method,
    o.payment_status,
    o.coupon_code,
    o.ordered_at,
    COUNT(oi.id) AS line_items,
    COALESCE(SUM(oi.quantity), 0) AS total_units
FROM orders o
JOIN users u ON o.user_id = u.id
LEFT JOIN order_items oi ON oi.order_id = o.id
GROUP BY
    o.id, o.order_number, o.user_id, u.first_name, u.last_name, u.email,
    o.subtotal, o.shipping_charge, o.tax_amount, o.discount_amount,
    o.total_amount, o.status, o.payment_method, o.payment_status,
    o.coupon_code, o.ordered_at;

CREATE OR REPLACE VIEW vw_genre_analytics AS
SELECT
    COALESCE(genre, 'Uncategorized') AS genre,
    COUNT(*) AS book_count,
    SUM(stock_quantity) AS total_stock,
    ROUND(AVG(fn_effective_price(price, discounted_price)), 2) AS avg_effective_price,
    ROUND(AVG(rating), 2) AS avg_rating,
    SUM(sold_count) AS total_sold,
    ROUND(SUM(sold_count * fn_effective_price(price, discounted_price)), 2) AS estimated_gross_sales
FROM books
WHERE active = 1
GROUP BY COALESCE(genre, 'Uncategorized');

CREATE OR REPLACE VIEW vw_low_stock_books AS
SELECT
    id,
    title,
    author,
    isbn,
    genre,
    stock_quantity,
    sold_count,
    fn_effective_price(price, discounted_price) AS effective_price
FROM books
WHERE active = 1 AND stock_quantity <= 75
ORDER BY stock_quantity ASC;

-- Window Function View: Ranks books inside each genre and computes genre sales share %
CREATE OR REPLACE VIEW vw_book_sales_ranking AS
SELECT
    b.id,
    b.title,
    b.genre,
    b.sold_count,
    b.rating,
    fn_effective_price(b.price, b.discounted_price) AS effective_price,
    DENSE_RANK() OVER (PARTITION BY COALESCE(b.genre, 'Uncategorized') ORDER BY b.sold_count DESC) AS genre_sales_rank,
    ROUND(
        (b.sold_count * 100.0) / NULLIF(SUM(b.sold_count) OVER (PARTITION BY COALESCE(b.genre, 'Uncategorized')), 0),
        2
    ) AS genre_share_pct
FROM books b
WHERE b.active = 1;

-- CTE + Function View: Customer spending analytics & loyalty tier
CREATE OR REPLACE VIEW vw_customer_spending_analytics AS
WITH customer_orders AS (
    SELECT
        o.user_id,
        COUNT(*) AS total_orders,
        COALESCE(SUM(o.total_amount), 0.00) AS total_spend,
        MAX(o.ordered_at) AS last_order_at
    FROM orders o
    WHERE o.status <> 'CANCELLED'
    GROUP BY o.user_id
)
SELECT
    u.id AS user_id,
    CONCAT(u.first_name, ' ', u.last_name) AS customer_name,
    u.email,
    u.role,
    COALESCE(co.total_orders, 0) AS total_orders,
    COALESCE(co.total_spend, 0.00) AS total_spend,
    fn_customer_tier(u.id) AS loyalty_tier,
    co.last_order_at
FROM users u
LEFT JOIN customer_orders co ON co.user_id = u.id;

-- ----------------------------------------------------------------------------
-- TRIGGERS (Auditing & Data Integrity)
-- ----------------------------------------------------------------------------
DELIMITER $$

DROP TRIGGER IF EXISTS trg_books_stock_audit$$
CREATE TRIGGER trg_books_stock_audit
AFTER UPDATE ON books
FOR EACH ROW
BEGIN
    IF OLD.stock_quantity <> NEW.stock_quantity THEN
        INSERT INTO inventory_audit_log (
            book_id, book_title, previous_stock, new_stock, delta, change_source
        ) VALUES (
            NEW.id,
            NEW.title,
            OLD.stock_quantity,
            NEW.stock_quantity,
            NEW.stock_quantity - OLD.stock_quantity,
            'MYSQL_STOCK_TRIGGER'
        );
    END IF;
END$$

DROP TRIGGER IF EXISTS trg_orders_status_audit$$
CREATE TRIGGER trg_orders_status_audit
AFTER UPDATE ON orders
FOR EACH ROW
BEGIN
    IF OLD.status <> NEW.status THEN
        INSERT INTO order_status_audit (order_id, order_number, old_status, new_status)
        VALUES (NEW.id, NEW.order_number, OLD.status, NEW.status);
    END IF;
END$$

DROP TRIGGER IF EXISTS trg_order_items_before_insert$$
CREATE TRIGGER trg_order_items_before_insert
BEFORE INSERT ON order_items
FOR EACH ROW
BEGIN
    IF NEW.quantity <= 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Order item quantity must be greater than zero';
    END IF;
END$$

DROP TRIGGER IF EXISTS trg_reviews_sync_rating_insert$$
CREATE TRIGGER trg_reviews_sync_rating_insert
AFTER INSERT ON reviews
FOR EACH ROW
BEGIN
    UPDATE books
    SET rating = COALESCE((SELECT ROUND(AVG(r.rating), 1) FROM reviews r WHERE r.book_id = NEW.book_id), 0.0),
        review_count = (SELECT COUNT(*) FROM reviews r WHERE r.book_id = NEW.book_id)
    WHERE id = NEW.book_id;
END$$

DROP TRIGGER IF EXISTS trg_reviews_sync_rating_update$$
CREATE TRIGGER trg_reviews_sync_rating_update
AFTER UPDATE ON reviews
FOR EACH ROW
BEGIN
    UPDATE books
    SET rating = COALESCE((SELECT ROUND(AVG(r.rating), 1) FROM reviews r WHERE r.book_id = NEW.book_id), 0.0),
        review_count = (SELECT COUNT(*) FROM reviews r WHERE r.book_id = NEW.book_id)
    WHERE id = NEW.book_id;
END$$

-- ----------------------------------------------------------------------------
-- STORED PROCEDURES (Including Explicit SQL CURSOR & OUT Parameters)
-- ----------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_get_sales_dashboard$$
CREATE PROCEDURE sp_get_sales_dashboard()
BEGIN
    SELECT
        (SELECT COUNT(*) FROM books WHERE active = 1) AS total_active_books,
        (SELECT COALESCE(SUM(stock_quantity), 0) FROM books WHERE active = 1) AS total_inventory_units,
        (SELECT COUNT(*) FROM users WHERE active = 1) AS total_users,
        (SELECT COUNT(*) FROM orders) AS total_orders,
        (SELECT COALESCE(SUM(total_amount), 0.00) FROM orders WHERE status <> 'CANCELLED') AS total_order_value,
        (SELECT COALESCE(SUM(total_amount), 0.00) FROM orders WHERE payment_status = 'PAID') AS paid_revenue,
        (SELECT COUNT(*) FROM books WHERE active = 1 AND stock_quantity <= 20) AS critical_low_stock_count,
        (SELECT COUNT(*) FROM reviews) AS total_reviews;
END$$

DROP PROCEDURE IF EXISTS sp_restock_book$$
CREATE PROCEDURE sp_restock_book(
    IN p_book_id BIGINT,
    IN p_add_qty INT
)
BEGIN
    DECLARE v_exists INT DEFAULT 0;

    IF p_add_qty <= 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Restock quantity must be positive';
    END IF;

    SELECT COUNT(*) INTO v_exists FROM books WHERE id = p_book_id AND active = 1;
    IF v_exists = 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Active book not found for restocking';
    END IF;

    UPDATE books
    SET stock_quantity = stock_quantity + p_add_qty,
        updated_at = CURRENT_TIMESTAMP
    WHERE id = p_book_id;

    SELECT id, title, stock_quantity, updated_at
    FROM books
    WHERE id = p_book_id;
END$$

DROP PROCEDURE IF EXISTS sp_validate_coupon$$
CREATE PROCEDURE sp_validate_coupon(
    IN  p_code     VARCHAR(50),
    IN  p_subtotal DECIMAL(10, 2),
    OUT p_valid    TINYINT(1),
    OUT p_discount DECIMAL(10, 2),
    OUT p_message  VARCHAR(255)
)
BEGIN
    DECLARE v_type VARCHAR(20);
    DECLARE v_val DECIMAL(10, 2);
    DECLARE v_min DECIMAL(10, 2);
    DECLARE v_max DECIMAL(10, 2);
    DECLARE v_limit INT;
    DECLARE v_used INT;
    DECLARE v_active TINYINT(1);
    DECLARE v_from DATETIME;
    DECLARE v_until DATETIME;
    DECLARE v_found INT DEFAULT 0;

    SET p_valid = 0;
    SET p_discount = 0.00;
    SET p_message = 'Invalid coupon code';

    SELECT COUNT(*) INTO v_found FROM coupons WHERE UPPER(code) = UPPER(p_code);

    IF v_found > 0 THEN
        SELECT discount_type, discount_value, minimum_order_amount, maximum_discount,
               usage_limit, used_count, active, valid_from, valid_until
        INTO v_type, v_val, v_min, v_max, v_limit, v_used, v_active, v_from, v_until
        FROM coupons
        WHERE UPPER(code) = UPPER(p_code)
        LIMIT 1;

        IF v_active = 0 THEN
            SET p_message = 'Coupon is inactive';
        ELSEIF v_used >= v_limit THEN
            SET p_message = 'Coupon usage limit reached';
        ELSEIF v_from IS NOT NULL AND NOW() < v_from THEN
            SET p_message = 'Coupon is not active yet';
        ELSEIF v_until IS NOT NULL AND NOW() > v_until THEN
            SET p_message = 'Coupon has expired';
        ELSEIF p_subtotal < v_min THEN
            SET p_message = CONCAT('Minimum order of INR ', v_min, ' required');
        ELSE
            IF v_type = 'PERCENTAGE' THEN
                SET p_discount = ROUND((p_subtotal * v_val) / 100.0, 2);
            ELSE
                SET p_discount = v_val;
            END IF;

            IF v_max IS NOT NULL AND p_discount > v_max THEN
                SET p_discount = v_max;
            END IF;

            IF p_discount > p_subtotal THEN
                SET p_discount = p_subtotal;
            END IF;

            SET p_valid = 1;
            SET p_message = CONCAT('Coupon applied! Discount: INR ', p_discount);
        END IF;
    END IF;
END$$

-- Cursor-based Stored Procedure: Scans active inventory and refreshes reorder_alerts
DROP PROCEDURE IF EXISTS sp_generate_reorder_alerts$$
CREATE PROCEDURE sp_generate_reorder_alerts()
BEGIN
    DECLARE v_done INT DEFAULT 0;
    DECLARE v_id BIGINT;
    DECLARE v_title VARCHAR(255);
    DECLARE v_stock INT;
    DECLARE v_sold INT;
    DECLARE v_severity VARCHAR(20);
    DECLARE v_rec_qty INT;
    DECLARE v_alerts_created INT DEFAULT 0;

    DECLARE cur_books CURSOR FOR
        SELECT id, title, stock_quantity, sold_count
        FROM books
        WHERE active = 1;

    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_done = 1;

    DELETE FROM reorder_alerts;

    OPEN cur_books;
    read_loop: LOOP
        FETCH cur_books INTO v_id, v_title, v_stock, v_sold;
        IF v_done = 1 THEN
            LEAVE read_loop;
        END IF;

        IF v_stock <= 20 THEN
            SET v_severity = 'CRITICAL';
            SET v_rec_qty = 100;
        ELSEIF v_stock <= 75 THEN
            SET v_severity = 'LOW';
            SET v_rec_qty = 50;
        ELSEIF v_sold >= 10000 AND v_stock <= 150 THEN
            SET v_severity = 'REORDER_SOON';
            SET v_rec_qty = 40;
        ELSE
            SET v_severity = NULL;
        END IF;

        IF v_severity IS NOT NULL THEN
            INSERT INTO reorder_alerts (book_id, title, stock_quantity, sold_count, severity, recommended_qty)
            VALUES (v_id, v_title, v_stock, v_sold, v_severity, v_rec_qty);
            SET v_alerts_created = v_alerts_created + 1;
        END IF;
    END LOOP;
    CLOSE cur_books;

    SELECT v_alerts_created AS alerts_generated, NOW() AS refreshed_at;
END$$

DELIMITER ;
