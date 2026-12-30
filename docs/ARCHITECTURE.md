# System Architecture — BookStore DBMS

## 1. Layered Polyglot Architecture

The application separates presentation, transport, business logic, and relational persistence into clean, independently maintainable layers:

1. **Presentation Layer (HTML5 + CSS3 + Fetch API)**
   - Storefront pages (`index.html`, `shop.html`, `book-detail.html`, `cart.html`, `orders.html`, `wishlist.html`, `profile.html`, `login.html`, `register.html`).
   - Operations & DBMS pages (`admin.html`, `dbms-console.html`).
   - Centralized design tokens and responsive components in `src/main/resources/static/css/style.css` and unified REST client in `src/main/resources/static/js/app.js`.

2. **Java Backend Service (`:8080`, Spring Boot 3.3.5 + JDBC)**
   - **Controllers (`com.bookstore.controller`)**: Request validation, Spring Security RBAC (`ROLE_USER` / `ROLE_ADMIN`), unified exception responses (`GlobalExceptionHandler`).
   - **Services (`com.bookstore.service`)**: Orchestrates catalog, cart, order, review, and wishlist workflows.
   - **JDBC Persistence Layer (`com.bookstore.jdbc`)**:
     - `JdbcConnectionManager`: HikariCP pooling + `DatabaseMetaData` inspection.
     - `BookJdbcDao`: Parameterized `PreparedStatement` CRUD, pagination, sorting, search.
     - `OrderJdbcDao`: Explicit ACID transaction (`setAutoCommit(false)`, `FOR UPDATE` row lock, `commit`/`rollback`).
     - `DbmsInspectorJdbcDao`: `CallableStatement` stored procedure invocation, `Savepoint` partial rollback demonstration, and view queries.

3. **Python Backend Service (`:5000`, Flask 3.1 + ODBC)**
   - **Routes (`python_api/app/routes`)**: Modular Flask Blueprints mirroring full CRUD + analytics + CSV export + `EXPLAIN` query plan analysis.
   - **ODBC Persistence Layer (`python_api/app/odbc` & `repositories`)**:
     - `connection.py`: Dynamic MySQL Connector/ODBC driver/DSN discovery via `pyodbc`.
     - Parameterized `?` SQL execution, ODBC catalog inspection (`cursor.tables()`, `cursor.columns()`), stored procedures (`CALL`), and ACID transaction checkout.

4. **Database Layer (`:3306`, Docker MySQL 8.4)**
   - Shared relational database (`bookstore_db`) initialized automatically via `database/init/01_schema.sql`, `02_views_functions_procs.sql`, and `03_seed.sql`.
