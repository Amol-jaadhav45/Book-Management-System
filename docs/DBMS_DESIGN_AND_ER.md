# DBMS Design, ER Diagram, Normalization & Advanced Concepts

## 1. Entity-Relationship (ER) Diagram

```mermaid
erDiagram
    USERS ||--o{ ADDRESSES : "owns (1:N)"
    USERS ||--|| CARTS : "has (1:1)"
    USERS ||--o{ ORDERS : "places (1:N)"
    USERS ||--o{ REVIEWS : "writes (1:N)"
    USERS }o--o{ BOOKS : "wishlists (M:N user_wishlist)"
    CARTS ||--o{ CART_ITEMS : "contains (1:N)"
    BOOKS ||--o{ CART_ITEMS : "added_to (1:N)"
    ORDERS ||--o{ ORDER_ITEMS : "contains (1:N)"
    BOOKS ||--o{ ORDER_ITEMS : "ordered_as (1:N)"
    ADDRESSES ||--o{ ORDERS : "shipped_to (1:N)"
    BOOKS ||--o{ REVIEWS : "receives (1:N)"
    BOOKS ||--o{ INVENTORY_AUDIT_LOG : "stock_audited_by (1:N)"
    BOOKS ||--o{ REORDER_ALERTS : "monitored_by (1:1)"
    ORDERS ||--o{ ORDER_STATUS_AUDIT : "status_audited_by (1:N)"
```

---

## 2. Normalization Proofs (1NF → 2NF → 3NF → BCNF)

| Normal Form | Guarantee | How Applied in `bookstore_db` |
| :--- | :--- | :--- |
| **1NF** | Atomic values, no repeating groups, defined PK | `users` separates `first_name` & `last_name`; `order_items` stores one book line per row; every table has a primary key. |
| **2NF** | No partial dependency on composite PKs | `user_wishlist` PK `(user_id, book_id)` only holds `added_at` depending on the full pair; `cart_items` uses `(cart_id, book_id)` with `quantity` depending on the whole key. |
| **3NF** | No transitive non-key dependencies | Customer contact details live only in `users`; book catalog details live only in `books` (orders/reviews reference `user_id` and `book_id` via foreign keys). Historical price snapshots in `order_items` preserve immutable accounting facts. |
| **BCNF** | Every determinant is a candidate key | Unique candidate keys (`users.email`, `books.isbn`, `orders.order_number`, `coupons.code`) are enforced with explicit `UNIQUE` constraints. |

---

## 3. Comprehensive DBMS Concepts Catalog

| DBMS Concept | SQL / Code Artifact |
| :--- | :--- |
| **DDL & Integrity Constraints** | `PRIMARY KEY`, `FOREIGN KEY` (`CASCADE`/`RESTRICT`/`SET NULL`), `UNIQUE`, `CHECK`, `NOT NULL`, `DEFAULT` in `database/init/01_schema.sql` |
| **Indexing Strategy** | B-Tree composite indexes (`idx_books_genre_active`, `idx_orders_status_date`) + `FULLTEXT INDEX idx_books_fulltext` |
| **SQL Views** | `vw_book_catalog_summary`, `vw_order_details`, `vw_genre_analytics`, `vw_low_stock_books` |
| **Window Functions** | `vw_book_sales_ranking` (`DENSE_RANK() OVER (PARTITION BY genre ...)`, `SUM() OVER (...)`) |
| **Common Table Expressions (CTE)** | `vw_customer_spending_analytics` (`WITH customer_orders AS (...)`) |
| **User-Defined Functions** | `fn_effective_price(price, discounted_price)`, `fn_customer_tier(user_id)` |
| **Triggers (DML Auditing & Integrity)** | `trg_books_stock_audit`, `trg_orders_status_audit`, `trg_order_items_before_insert`, `trg_reviews_sync_rating_insert`, `trg_reviews_sync_rating_update` |
| **Stored Procedures + `OUT` Params** | `sp_get_sales_dashboard()`, `sp_restock_book()`, `sp_validate_coupon()` |
| **Explicit SQL `CURSOR` + Handler** | `sp_generate_reorder_alerts()` (`DECLARE CURSOR`, `DECLARE CONTINUE HANDLER FOR NOT FOUND`) |
| **ACID Transactions & Locking** | `OrderJdbcDao` & `OrderOdbcRepository` (`autocommit=false`, `SELECT ... FOR UPDATE`, `commit`/`rollback`) |
| **Transaction `SAVEPOINT`** | `DbmsInspectorJdbcDao.demonstrateAcidSavepoint()` (`setSavepoint()`, `rollback(Savepoint)`) |
| **Catalog Metadata & Execution Plans** | JDBC `DatabaseMetaData`, ODBC `cursor.tables()`/`cursor.columns()`, and `EXPLAIN` analyzer (`/api/py/dbms/explain`) |
