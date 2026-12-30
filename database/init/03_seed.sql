-- ============================================================================
-- BookStore DBMS - 03: Idempotent Seed Data
-- ============================================================================
USE bookstore_db;

INSERT IGNORE INTO users (id, first_name, last_name, email, password, phone, role, active, email_verified) VALUES
(1, 'Admin', 'User', 'admin@bookstore.com', '$2b$10$73.DxN63tTGGHJK9A1teGO9mF6BAw5ZV4TiXdfmjoWigBel0iPRIi', '+91-9000000001', 'ROLE_ADMIN', 1, 1),
(2, 'Rahul', 'Kumar', 'rahul@gmail.com', '$2b$10$.e3oACwwrktKr4Ut20pCUeMbu1Q69bVpMEWTluHRAJ2CCn5vD/yBe', '+91-9876543210', 'ROLE_USER', 1, 1);

INSERT IGNORE INTO addresses (id, user_id, full_name, phone, address_line1, address_line2, city, state, pincode, country, is_default, type) VALUES
(1, 2, 'Rahul Kumar', '+91-9876543210', '42 MG Road, Indiranagar', 'Near Metro Station', 'Bengaluru', 'Karnataka', '560038', 'India', 1, 'HOME');

INSERT IGNORE INTO books (
    id, title, author, isbn, price, discounted_price, stock_quantity,
    description, genre, language, pages, publisher, published_date,
    cover_image_url, rating, review_count, sold_count,
    featured, active, new_arrival, best_seller
) VALUES
(1, 'The Alchemist', 'Paulo Coelho', '978-0062315007', 599.00, 349.00, 150,
 'A magical story about Santiago, an Andalusian shepherd boy who yearns to travel in search of a worldly treasure as extravagant as any ever found.',
 'Fiction', 'English', 197, 'HarperOne', '1988-01-01',
 'https://covers.openlibrary.org/b/isbn/9780062315007-L.jpg', 4.8, 2450, 5000, 1, 1, 0, 1),

(2, 'Atomic Habits', 'James Clear', '978-0735211292', 799.00, 499.00, 200,
 'Tiny Changes, Remarkable Results. An Easy & Proven Way to Build Good Habits & Break Bad Ones.',
 'Self-Help', 'English', 320, 'Avery', '2018-10-16',
 'https://covers.openlibrary.org/b/isbn/9780735211292-L.jpg', 4.9, 8900, 12000, 1, 1, 0, 1),

(3, 'Harry Potter and the Philosopher''s Stone', 'J.K. Rowling', '978-0439708180', 499.00, 299.00, 300,
 'Harry Potter has never even heard of Hogwarts when the letters start dropping on the doormat at number four, Privet Drive.',
 'Fantasy', 'English', 309, 'Scholastic', '1997-06-26',
 'https://covers.openlibrary.org/b/isbn/9780439708180-L.jpg', 4.9, 15000, 25000, 1, 1, 0, 1),

(4, 'Rich Dad Poor Dad', 'Robert T. Kiyosaki', '978-1612680194', 449.00, 249.00, 180,
 'What the Rich Teach Their Kids About Money That the Poor and Middle Class Do Not!',
 'Finance', 'English', 336, 'Plata Publishing', '1997-04-01',
 'https://covers.openlibrary.org/b/isbn/9781612680194-L.jpg', 4.7, 6700, 9000, 1, 1, 0, 1),

(5, 'The Psychology of Money', 'Morgan Housel', '978-0857197689', 650.00, 399.00, 120,
 'Timeless lessons on wealth, greed, and happiness doing well with money isn''t necessarily about what you know.',
 'Finance', 'English', 256, 'Harriman House', '2020-09-08',
 'https://covers.openlibrary.org/b/isbn/9780857197689-L.jpg', 4.8, 4200, 7000, 0, 1, 1, 1),

(6, 'To Kill a Mockingbird', 'Harper Lee', '978-0061935466', 450.00, NULL, 90,
 'The unforgettable novel of a childhood in a sleepy Southern town and the crisis of conscience that rocked it.',
 'Classic', 'English', 336, 'Harper Perennial', '1960-07-11',
 'https://covers.openlibrary.org/b/isbn/9780061935466-L.jpg', 4.8, 9100, 11000, 0, 1, 0, 1),

(7, 'Deep Work', 'Cal Newport', '978-1455586691', 699.00, 449.00, 65,
 'Rules for Focused Success in a Distracted World.',
 'Self-Help', 'English', 304, 'Grand Central Publishing', '2016-01-05',
 'https://covers.openlibrary.org/b/isbn/9781455586691-L.jpg', 4.7, 3800, 6000, 0, 1, 1, 0),

(8, '1984', 'George Orwell', '978-0451524935', 399.00, 199.00, 140,
 'A dystopian social science fiction novel and cautionary tale. Winston Smith secretly hates the Party.',
 'Classic', 'English', 328, 'Signet Classic', '1949-06-08',
 'https://covers.openlibrary.org/b/isbn/9780451524935-L.jpg', 4.7, 11200, 18000, 0, 1, 0, 1),

(9, 'Zero to One', 'Peter Thiel', '978-0804139021', 599.00, 379.00, 18,
 'Notes on Startups, or How to Build the Future.',
 'Business', 'English', 224, 'Crown Business', '2014-09-16',
 'https://covers.openlibrary.org/b/isbn/9780804139021-L.jpg', 4.6, 2900, 4500, 0, 1, 1, 0),

(10, 'The Midnight Library', 'Matt Haig', '978-0525559474', 549.00, 349.00, 85,
 'Between life and death there is a library, and within that library, the shelves go on forever.',
 'Fiction', 'English', 304, 'Viking', '2020-09-29',
 'https://covers.openlibrary.org/b/isbn/9780525559474-L.jpg', 4.5, 5600, 8000, 1, 1, 1, 0),

(11, 'Think and Grow Rich', 'Napoleon Hill', '978-1585424337', 349.00, 199.00, 200,
 'This book contains money-making secrets that can change your life.',
 'Self-Help', 'English', 320, 'Thinking Grows Rich', '1937-03-26',
 'https://covers.openlibrary.org/b/isbn/9781585424337-L.jpg', 4.6, 7800, 14000, 0, 1, 0, 1),

(12, 'The Great Gatsby', 'F. Scott Fitzgerald', '978-0743273565', 299.00, NULL, 110,
 'A story of the fabulously wealthy Jay Gatsby and his love for the beautiful Daisy Buchanan.',
 'Classic', 'English', 180, 'Scribner', '1925-04-10',
 'https://covers.openlibrary.org/b/isbn/9780743273565-L.jpg', 4.4, 8300, 9500, 0, 1, 0, 0),

(13, 'Designing Data-Intensive Applications', 'Martin Kleppmann', '978-1449373320', 1299.00, 999.00, 14,
 'The Big Ideas Behind Reliable, Scalable, and Maintainable Systems — essential DBMS and distributed systems reading.',
 'Technology', 'English', 616, 'O''Reilly Media', '2017-03-16',
 'https://covers.openlibrary.org/b/isbn/9781449373320-L.jpg', 4.9, 5400, 6200, 1, 1, 1, 1);

INSERT IGNORE INTO coupons (id, code, description, discount_type, discount_value, minimum_order_amount, maximum_discount, usage_limit, used_count, per_user_limit, active, valid_from, valid_until) VALUES
(1, 'WELCOME20', '20% off for new users', 'PERCENTAGE', 20.00, 300.00, 200.00, 1000, 0, 1, 1, NOW(), DATE_ADD(NOW(), INTERVAL 1 YEAR)),
(2, 'FLAT100', 'INR 100 off on orders above INR 500', 'FIXED_AMOUNT', 100.00, 500.00, 100.00, 500, 0, 1, 1, NOW(), DATE_ADD(NOW(), INTERVAL 6 MONTH)),
(3, 'BOOK50', 'INR 50 off on orders above INR 200', 'FIXED_AMOUNT', 50.00, 200.00, 50.00, 200, 0, 1, 1, NOW(), DATE_ADD(NOW(), INTERVAL 3 MONTH));

INSERT IGNORE INTO orders (id, order_number, user_id, address_id, subtotal, shipping_charge, tax_amount, discount_amount, total_amount, status, payment_method, payment_status, coupon_code, estimated_delivery) VALUES
(1, 'ORD-2026-10001', 2, 1, 848.00, 0.00, 42.40, 100.00, 790.40, 'DELIVERED', 'UPI', 'PAID', 'FLAT100', DATE_ADD(NOW(), INTERVAL 2 DAY)),
(2, 'ORD-2026-10002', 2, 1, 999.00, 0.00, 49.95, 199.80, 849.15, 'CONFIRMED', 'CREDIT_CARD', 'PAID', 'WELCOME20', DATE_ADD(NOW(), INTERVAL 5 DAY));

INSERT IGNORE INTO order_items (id, order_id, book_id, quantity, unit_price, discounted_price, total_price) VALUES
(1, 1, 1, 1, 599.00, 349.00, 349.00),
(2, 1, 2, 1, 799.00, 499.00, 499.00),
(3, 2, 13, 1, 1299.00, 999.00, 999.00);

INSERT IGNORE INTO user_wishlist (user_id, book_id) VALUES
(2, 3),
(2, 5),
(2, 13);

INSERT IGNORE INTO reviews (id, user_id, book_id, rating, title, comment, verified, helpful_count) VALUES
(1, 2, 1, 5, 'Inspiring classic', 'A timeless journey about following your personal legend.', 1, 12),
(2, 2, 2, 5, 'Life-changing framework', 'Practical habit stacking advice that actually works.', 1, 24),
(3, 2, 13, 5, 'Must-read for DBMS & Backend engineers', 'Explains transactions, replication, partitioning, and consensus with crystal clarity.', 1, 41);

UPDATE books SET rating = 4.8, review_count = 2450 WHERE id = 1;
UPDATE books SET rating = 4.9, review_count = 8900 WHERE id = 2;
UPDATE books SET rating = 4.9, review_count = 5400 WHERE id = 13;

-- Populate reorder_alerts via CURSOR stored procedure on initialization
CALL sp_generate_reorder_alerts();
