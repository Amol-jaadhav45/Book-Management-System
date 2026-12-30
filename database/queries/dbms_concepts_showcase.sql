-- ============================================================================
-- BookStore DBMS - Reference Queries Demonstrating Core & Advanced DBMS Concepts
-- ============================================================================
USE bookstore_db;

-- 1. INNER JOIN + GROUP BY + HAVING (Books generating > INR 500 in actual orders)
SELECT
    b.id,
    b.title,
    SUM(oi.quantity) AS units_ordered,
    SUM(oi.total_price) AS ordered_revenue
FROM books b
INNER JOIN order_items oi ON oi.book_id = b.id
GROUP BY b.id, b.title
HAVING SUM(oi.total_price) > 500.00
ORDER BY ordered_revenue DESC;

-- 2. CORRELATED SUBQUERY (Books priced above the average price of their genre)
SELECT b1.title, b1.genre, fn_effective_price(b1.price, b1.discounted_price) AS effective_price
FROM books b1
WHERE fn_effective_price(b1.price, b1.discounted_price) > (
    SELECT AVG(fn_effective_price(b2.price, b2.discounted_price))
    FROM books b2
    WHERE b2.genre = b1.genre AND b2.active = 1
);

-- 3. WINDOW FUNCTIONS (Ranking within Genre + Running Total)
SELECT * FROM vw_book_sales_ranking;

-- 4. COMMON TABLE EXPRESSION (CTE) + UDF
SELECT * FROM vw_customer_spending_analytics;

-- 5. SET OPERATIONS (Books either featured OR critically low on stock)
SELECT id, title, 'FEATURED' AS reason FROM books WHERE featured = 1
UNION
SELECT id, title, 'CRITICAL_STOCK' AS reason FROM books WHERE stock_quantity <= 20;

-- 6. FULLTEXT INDEX SEARCH
SELECT id, title, author, MATCH(title, author, description) AGAINST ('systems transactions' IN NATURAL LANGUAGE MODE) AS relevance
FROM books
WHERE MATCH(title, author, description) AGAINST ('systems transactions' IN NATURAL LANGUAGE MODE);

-- 7. EXECUTION PLAN ANALYSIS (EXPLAIN)
EXPLAIN SELECT * FROM books WHERE genre = 'Fiction' AND active = 1;

-- 8. ACID TRANSACTION WITH SAVEPOINT & ROLLBACK TO SAVEPOINT
START TRANSACTION;
UPDATE books SET stock_quantity = stock_quantity - 1 WHERE id = 1;
SAVEPOINT sp_after_first_update;
UPDATE books SET stock_quantity = stock_quantity - 5 WHERE id = 2;
ROLLBACK TO SAVEPOINT sp_after_first_update;
ROLLBACK; -- Cleanup demo
