# 📚 BookStore DBMS — Dual-Backend Book Management System

<p align="center">
  <img src="https://img.shields.io/badge/Java-17%2B%20(JDK%2026)-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java"/>
  <img src="https://img.shields.io/badge/Spring_Boot-3.3.5-6DB33F?style=for-the-badge&logo=spring-boot&logoColor=white" alt="Spring Boot"/>
  <img src="https://img.shields.io/badge/Python-3.14-3776AB?style=for-the-badge&logo=python&logoColor=white" alt="Python"/>
  <img src="https://img.shields.io/badge/Flask-3.1-000000?style=for-the-badge&logo=flask&logoColor=white" alt="Flask"/>
  <img src="https://img.shields.io/badge/MySQL-8.4%20(Docker)-4479A1?style=for-the-badge&logo=mysql&logoColor=white" alt="MySQL"/>
  <img src="https://img.shields.io/badge/Connectivity-JDBC_%26_ODBC-7C3AED?style=for-the-badge" alt="JDBC and ODBC"/>
  <img src="https://img.shields.io/badge/Frontend-HTML5_%26_CSS3-E34F26?style=for-the-badge&logo=html5&logoColor=white" alt="Frontend"/>
</p>

An enterprise-structured **Book Management & E-Commerce DBMS System** featuring a responsive **HTML5 & CSS3** frontend, a **Java Spring Boot** core service connected to MySQL via **JDBC**, and a **Python Flask** microservice connected to the same MySQL database via **ODBC (`pyodbc`)**.

---

## 📑 Table of Contents

- [🏛️ System Architecture](#-system-architecture)
- [🧠 DBMS Concepts Implemented](#-dbms-concepts-implemented)
- [🛠️ Tech Stack & Protocol Comparison](#️-tech-stack--protocol-comparison)
- [📂 Project Directory Structure](#-project-directory-structure)
- [🚀 Quick Start Guide](#-quick-start-guide)
- [🔑 Demo Credentials & Coupons](#-demo-credentials--coupons)
- [📡 REST API Reference](#-rest-api-reference)
- [🧪 Automated Tests](#-automated-tests)

---

## 🏛️ System Architecture

```text
┌──────────────────────────────────────────────────────────────────────────────┐
│                   PRESENTATION LAYER (HTML5 + CSS3 + Fetch API)              │
│   Storefront: index.html • shop.html • book-detail.html • cart.html          │
│               orders.html • wishlist.html • profile.html • login/register    │
│   DBMS & Ops: admin.html • dbms-console.html                                 │
└──────────────────────┬───────────────────────────────────┬───────────────────┘
                       │ REST JSON (:8080)                 │ REST JSON (:5000)
                       ▼                                   ▼
┌──────────────────────────────────────┐  ┌────────────────────────────────────┐
│     JAVA BACKEND (Spring Boot)       │  │      PYTHON BACKEND (Flask)        │
│     Protocol: JDBC (HikariCP)        │  │      Protocol: ODBC (pyodbc)       │
│  • BookJdbcDao (PreparedStatement)   │  │  • BookOdbcRepository              │
│  • OrderJdbcDao (ACID TX + FOR UPD)  │  │  • OrderOdbcRepository (ACID TX)   │
│  • DbmsInspectorJdbcDao (Savepoint,  │  │  • DbmsOdbcRepository (Catalog,    │
│    CallableStatement, MetaData)      │  │    EXPLAIN, Views, Cursor SP, CSV) │
└──────────────────────┬───────────────┘  └────────────────┬───────────────────┘
                       │ jdbc:mysql://localhost:3306       │ DRIVER={MySQL ODBC}
                       └──────────────────┬────────────────┘
                                          ▼
                   ┌──────────────────────────────────────────────┐
                   │        MYSQL 8.4 DATABASE (Docker)           │
                   │        Database: bookstore_db                │
                   │  13 Tables • 6 Views • 2 UDFs • 5 Triggers   │
                   │  4 Stored Procedures (incl. SQL CURSOR)      │
                   └──────────────────────────────────────────────┘
```

Additional documentation:
- [Architecture Overview](file:///d:/book%20management%20system/docs/ARCHITECTURE.md)
- [ER Diagram, Normalization (1NF–BCNF) & DBMS Design](file:///d:/book%20management%20system/docs/DBMS_DESIGN_AND_ER.md)

---

## 🧠 DBMS Concepts Implemented

| DBMS Concept | Implementation Details | Location |
| :--- | :--- | :--- |
| **Normalization (1NF → BCNF)** | 13 normalized tables eliminating repeating groups & transitive dependencies; candidate keys enforced via `UNIQUE` | [01_schema.sql](file:///d:/book%20management%20system/database/init/01_schema.sql) |
| **Integrity Constraints** | `PRIMARY KEY`, `FOREIGN KEY` (`CASCADE`, `RESTRICT`, `SET NULL`), `UNIQUE`, `CHECK`, `NOT NULL`, `DEFAULT` | [01_schema.sql](file:///d:/book%20management%20system/database/init/01_schema.sql) |
| **B-Tree & FULLTEXT Indexes** | Composite indexes (`idx_books_genre_active`, `idx_orders_status_date`) + `FULLTEXT INDEX idx_books_fulltext` | [01_schema.sql](file:///d:/book%20management%20system/database/init/01_schema.sql) |
| **User-Defined Functions (UDF)** | `fn_effective_price(price, discounted_price)` & `fn_customer_tier(user_id)` | [02_views_functions_procs.sql](file:///d:/book%20management%20system/database/init/02_views_functions_procs.sql) |
| **SQL Views + Joins** | `vw_book_catalog_summary`, `vw_order_details`, `vw_genre_analytics`, `vw_low_stock_books` | [02_views_functions_procs.sql](file:///d:/book%20management%20system/database/init/02_views_functions_procs.sql) |
| **Window Functions (`OVER`)** | `vw_book_sales_ranking` using `DENSE_RANK() OVER (PARTITION BY genre ...)` & `SUM() OVER (...)` | [02_views_functions_procs.sql](file:///d:/book%20management%20system/database/init/02_views_functions_procs.sql) |
| **Common Table Expressions (CTE)** | `vw_customer_spending_analytics` using `WITH customer_orders AS (...)` + `LEFT JOIN` | [02_views_functions_procs.sql](file:///d:/book%20management%20system/database/init/02_views_functions_procs.sql) |
| **DML Triggers** | `trg_books_stock_audit`, `trg_orders_status_audit`, `trg_order_items_before_insert`, `trg_reviews_sync_rating_*` | [02_views_functions_procs.sql](file:///d:/book%20management%20system/database/init/02_views_functions_procs.sql) |
| **Stored Procedures (`IN`/`OUT`)** | `sp_get_sales_dashboard()`, `sp_restock_book()`, `sp_validate_coupon(IN, IN, OUT, OUT, OUT)` | [02_views_functions_procs.sql](file:///d:/book%20management%20system/database/init/02_views_functions_procs.sql) |
| **SQL `CURSOR` + Handler** | `sp_generate_reorder_alerts()` using `DECLARE CURSOR` & `CONTINUE HANDLER FOR NOT FOUND` | [02_views_functions_procs.sql](file:///d:/book%20management%20system/database/init/02_views_functions_procs.sql) |
| **ACID Transactions & Locks** | Manual `autocommit=false`, `SELECT ... FOR UPDATE`, batch inserts, `commit()`/`rollback()` | [OrderJdbcDao.java](file:///d:/book%20management%20system/src/main/java/com/bookstore/jdbc/OrderJdbcDao.java), [order_repository.py](file:///d:/book%20management%20system/python_api/app/repositories/order_repository.py) |
| **JDBC `SAVEPOINT` Rollback** | Partial rollback demo using `Connection.setSavepoint()` & `rollback(Savepoint)` | [DbmsInspectorJdbcDao.java](file:///d:/book%20management%20system/src/main/java/com/bookstore/jdbc/DbmsInspectorJdbcDao.java) |
| **Catalog Metadata & `EXPLAIN`** | JDBC `DatabaseMetaData`, ODBC `cursor.tables()`/`columns()`, and ODBC `EXPLAIN` plan analyzer | [dbms_repository.py](file:///d:/book%20management%20system/python_api/app/repositories/dbms_repository.py), [dbms-console.html](file:///d:/book%20management%20system/src/main/resources/static/dbms-console.html) |

---

## 🛠️ Tech Stack & Protocol Comparison

| Aspect | Java Backend (`:8080`) | Python Backend (`:5000`) |
| :--- | :--- | :--- |
| **Framework** | Spring Boot 3.3.5 + Spring Security 6 | Flask 3.1.3 + Flask-CORS |
| **DB Protocol** | **JDBC** (Type-4 Pure Java Driver) | **ODBC** (Open Database Connectivity) |
| **Driver / Pool** | `mysql-connector-j` + HikariCP | `pyodbc` + MySQL Connector/ODBC |
| **Parameter Style** | `PreparedStatement` / `CallableStatement` (`?`) | `pyodbc` parameterized cursors (`?`) |
| **Shared Auth** | BCrypt Session Cookie + RBAC | BCrypt + Signed Bearer Token (`itsdangerous`) |

---

## 📂 Project Directory Structure

```text
book-management-system/
├── .editorconfig                             # Consistent formatting across languages
├── .env.example                              # MySQL, Java, Python, ODBC configuration template
├── .gitignore                                # Build/cache/secret ignore rules
├── docker-compose.yml                        # Docker MySQL 8.4 service definition
├── pom.xml                                   # Maven build & Spring Boot / JDBC / MySQL dependencies
├── mvnw.cmd                                  # Maven Wrapper (Windows)
├── START.bat                                 # Unified launcher (Docker + Python ODBC + Java JDBC)
├── README.md                                 # Project documentation
│
├── docs/                                     # Architecture & DBMS Design Specs
│   ├── ARCHITECTURE.md
│   └── DBMS_DESIGN_AND_ER.md
│
├── database/
│   ├── init/                                 # Auto-run by Docker MySQL in order
│   │   ├── 01_schema.sql                     # 13 3NF tables, constraints, B-Tree & FULLTEXT indexes
│   │   ├── 02_views_functions_procs.sql      # UDFs, Views, Window/CTE Views, Triggers, Cursor SP
│   │   └── 03_seed.sql                       # Initial books, users, orders, reviews, coupons
│   └── queries/
│       └── dbms_concepts_showcase.sql        # Standalone reference DBMS queries
│
├── src/
│   ├── main/java/com/bookstore/
│   │   ├── BookStoreApplication.java
│   │   ├── config/                           # SecurityConfig, CustomUserDetailsService, DataSeeder
│   │   ├── controller/                       # Book, Cart, Order, Auth, Admin, Review, Wishlist, Coupon, Dbms
│   │   ├── dto/                              # ApiResponse DTO
│   │   ├── jdbc/                             # Explicit JDBC DAOs, Pool Manager, Metrics, Savepoint
│   │   ├── model/                            # JPA/Relational Domain Entities
│   │   ├── repository/                       # Spring Data JPA Repositories
│   │   └── service/                          # Service Layer
│   ├── main/resources/
│   │   ├── application.properties            # Default profile (mysql) + server config
│   │   ├── application-mysql.properties      # JDBC MySQL HikariCP settings
│   │   ├── application-h2.properties         # Isolated H2 test profile
│   │   └── static/                           # HTML5 / CSS3 / Fetch API Frontend
│   │       ├── index.html, shop.html, book-detail.html, cart.html
│   │       ├── orders.html, wishlist.html, profile.html, login.html, register.html
│   │       ├── admin.html, dbms-console.html
│   │       ├── css/style.css
│   │       └── js/app.js
│   └── test/java/com/bookstore/              # JUnit 5 + JDBC + MockMvc Tests
│
└── python_api/                               # Python Flask + ODBC Microservice
    ├── pyproject.toml
    ├── requirements.txt
    ├── run.py
    ├── app/
    │   ├── __init__.py
    │   ├── auth_utils.py
    │   ├── config.py
    │   ├── odbc/                             # pyodbc connection manager & metrics
    │   ├── repositories/                     # ODBC CRUD, ACID Order, DBMS Inspector repositories
    │   └── routes/                           # Books, Auth, Cart, Orders, Reviews, Analytics, DBMS
    └── tests/
        └── test_python_api.py
```

---

## 🚀 Quick Start Guide

### Prerequisites
- **Docker Desktop** (for MySQL 8.4 container)
- **Java 17+** & **Maven 3.9+**
- **Python 3.10+** (`pip install -r python_api/requirements.txt`)
- **MySQL Connector/ODBC** (required on Windows for `pyodbc` to connect via ODBC):
  ```powershell
  winget install --id Oracle.MySQLConnectorODBC
  ```

### Run the Stack

1. **Start MySQL 8.4 container** (with Docker Desktop running):
   ```powershell
   docker compose up -d
   ```
2. **Start Python ODBC API (`:5000`)**:
   ```powershell
   python python_api/run.py
   ```
3. **Start Java JDBC Backend & Frontend (`:8080`)**:
   ```powershell
   mvn spring-boot:run
   ```
   *(Or run `START.bat` on Windows to launch all three steps.)*

Open in browser:
- **Storefront:** [http://localhost:8080](http://localhost:8080)
- **Live DBMS Console:** [http://localhost:8080/dbms-console.html](http://localhost:8080/dbms-console.html)
- **Admin CRUD Dashboard:** [http://localhost:8080/admin.html](http://localhost:8080/admin.html)
- **Python ODBC Health:** [http://localhost:5000/api/py/health](http://localhost:5000/api/py/health)

---

## 🔑 Demo Credentials & Coupons

| Role | Email | Password |
| :--- | :--- | :--- |
| **Admin** | `admin@bookstore.com` | `admin123` |
| **Customer** | `rahul@gmail.com` | `password123` |

Promo coupons: `WELCOME20` (20% off, min ₹300, max ₹200), `FLAT100` (₹100 off, min ₹500), `BOOK50` (₹50 off, min ₹200).

---

## 📡 REST API Reference

### Java JDBC API (`http://localhost:8080/api`)
| Domain | Endpoints | Notes |
| :--- | :--- | :--- |
| **Books** | `GET /api/books`, `GET /api/books/{id}`, `GET /api/books/search?q=`, `GET /api/books/filter`, `GET /api/books/genres` | `BookJdbcDao` (`PreparedStatement`) |
| **Auth** | `POST /api/auth/register`, `POST /api/auth/login-json`, `POST /api/auth/logout`, `GET /api/auth/me`, `PUT /api/auth/profile` | Spring Security + BCrypt |
| **Cart & Wishlist** | `GET/POST/PUT/DELETE /api/cart/**`, `GET/POST /api/wishlist/**` | Persistent MySQL storage |
| **Orders & Coupons** | `POST /api/orders/place`, `GET /api/orders/my-orders`, `PUT /api/orders/{id}/cancel`, `POST /api/coupons/validate` | ACID TX (`FOR UPDATE`) + `sp_validate_coupon` |
| **Reviews** | `GET/POST /api/books/{bookId}/reviews` | Triggers MySQL rating sync |
| **Admin (`ROLE_ADMIN`)** | `POST/PUT/DELETE /api/admin/books/**`, `POST /api/admin/books/{id}/restock`, `GET/PUT /api/admin/orders/**` | `sp_restock_book` + `vw_order_details` |
| **DBMS Console** | `GET /api/dbms/jdbc/status`, `/schema`, `/dashboard`, `/views/{name}`, `/compare`, `POST /reorder-alerts`, `POST /acid-savepoint-demo` | `DatabaseMetaData`, `Savepoint`, `CallableStatement` |

### Python ODBC API (`http://localhost:5000/api/py`)
| Domain | Endpoints | Notes |
| :--- | :--- | :--- |
| **Health & DBMS** | `GET /api/py/health`, `GET /api/py/dbms/status`, `/schema`, `/dashboard`, `/views/{name}`, `POST /reorder-alerts`, `POST /query`, `POST /explain` | `pyodbc` + `EXPLAIN` + Cursor SP |
| **Books CRUD** | `GET/POST /api/py/books`, `GET/PUT/DELETE /api/py/books/{id}`, `GET /api/py/books/genres` | Full ODBC CRUD |
| **Auth** | `POST /api/py/auth/register`, `POST /api/py/auth/login`, `GET /api/py/auth/me`, `GET /api/py/auth/users` | BCrypt + Signed Bearer Token |
| **Cart, Orders & Reviews** | `GET/POST/PUT/DELETE /api/py/cart/**`, `GET/POST /api/py/orders/**`, `GET/POST /api/py/books/{id}/reviews` | ODBC ACID transaction checkout |
| **Analytics & Reports** | `GET /api/py/analytics/dashboard`, `/genres`, `/low-stock`, `/audit-log`, `/export/catalog.csv` | SQL Views + CSV export |

---

## 🧪 Automated Tests

```powershell
# Java JUnit 5 + JDBC + MockMvc integration tests (isolated H2 MySQL-mode profile)
mvn test

# Python Pytest API & SQL safety tests
python -m pytest python_api/tests -v
```
