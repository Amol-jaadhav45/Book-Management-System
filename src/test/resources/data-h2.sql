INSERT INTO users (first_name, last_name, email, password, phone, shipping_address, role, mfa_enabled, active, email_verified) VALUES
('Admin', 'User', 'admin@bookstore.com', '$2b$10$73.DxN63tTGGHJK9A1teGO9mF6BAw5ZV4TiXdfmjoWigBel0iPRIi', '+91-9000000001', 'BookStore HQ, Pune 411001', 'ROLE_ADMIN', FALSE, TRUE, TRUE),
('Rahul', 'Kumar', 'rahul@gmail.com', '$2b$10$.e3oACwwrktKr4Ut20pCUeMbu1Q69bVpMEWTluHRAJ2CCn5vD/yBe', '+91-9876543210', '221B MG Road, Pune 411001', 'ROLE_USER', TRUE, TRUE, TRUE);

INSERT INTO books (title, author, isbn, price, discounted_price, stock_quantity, genre, rating, review_count, sold_count, featured, active, new_arrival, best_seller) VALUES
('The Alchemist', 'Paulo Coelho', '978-0062315007', 599.00, 349.00, 150, 'Fiction', 4.8, 2450, 5000, TRUE, TRUE, FALSE, TRUE),
('Atomic Habits', 'James Clear', '978-0735211292', 799.00, 499.00, 200, 'Self-Help', 4.9, 8900, 12000, TRUE, TRUE, FALSE, TRUE),
('Designing Data-Intensive Applications', 'Martin Kleppmann', '978-1449373320', 1299.00, 999.00, 14, 'Technology', 4.9, 5400, 6200, TRUE, TRUE, TRUE, TRUE),
('Deep Work', 'Cal Newport', '978-1455586691', 699.00, 449.00, 65, 'Self-Help', 4.7, 3800, 6000, FALSE, TRUE, TRUE, FALSE);

INSERT INTO coupons (code, description, discount_type, discount_value, minimum_order_amount, maximum_discount, usage_limit, used_count, active) VALUES
('WELCOME20', '20% off', 'PERCENTAGE', 20.00, 300.00, 200.00, 1000, 0, TRUE),
('FLAT100', 'INR 100 off', 'FIXED_AMOUNT', 100.00, 500.00, 100.00, 500, 0, TRUE);

INSERT INTO orders (order_number, user_id, subtotal, shipping_charge, tax_amount, discount_amount, total_amount, status, payment_method, payment_status, shipping_address) VALUES
('ORD-TEST-1', 2, 848.00, 0.00, 42.40, 0.00, 890.40, 'DELIVERED', 'UPI', 'PAID', '221B MG Road, Pune 411001');

INSERT INTO order_items (order_id, book_id, quantity, unit_price, discounted_price, total_price) VALUES
(1, 1, 1, 599.00, 349.00, 349.00),
(1, 2, 1, 799.00, 499.00, 499.00);
