package com.bookstore.jdbc;

import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

/**
 * JDBC DBMS Metadata, Views, Triggers, and Stored Procedures Inspector.
 * Uses DatabaseMetaData and CallableStatement.
 */
@Repository
public class DbmsInspectorJdbcDao {

    private static final Set<String> ALLOWED_VIEWS = Set.of(
        "vw_book_catalog_summary",
        "vw_order_details",
        "vw_genre_analytics",
        "vw_low_stock_books",
        "vw_book_sales_ranking",
        "vw_customer_spending_analytics",
        "inventory_audit_log",
        "order_status_audit",
        "reorder_alerts"
    );

    private final JdbcConnectionManager connectionManager;
    private final JdbcMetricsTracker metricsTracker;

    public DbmsInspectorJdbcDao(JdbcConnectionManager connectionManager, JdbcMetricsTracker metricsTracker) {
        this.connectionManager = connectionManager;
        this.metricsTracker = metricsTracker;
    }

    public Map<String, Object> getSchemaMetadata() {
        long start = System.currentTimeMillis();
        Map<String, Object> schema = new LinkedHashMap<>();
        List<Map<String, Object>> tables = new ArrayList<>();
        List<Map<String, Object>> foreignKeys = new ArrayList<>();
        List<Map<String, Object>> views = new ArrayList<>();
        List<Map<String, Object>> triggers = new ArrayList<>();
        List<Map<String, Object>> procedures = new ArrayList<>();
        List<Map<String, Object>> indexes = new ArrayList<>();

        try (Connection conn = connectionManager.getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            String catalog = conn.getCatalog();
            String schemaPattern = isMySql(meta) ? null : "PUBLIC";

            try (ResultSet rs = meta.getTables(catalog, schemaPattern, "%", new String[]{"TABLE"})) {
                while (rs.next()) {
                    String tableName = rs.getString("TABLE_NAME");
                    Map<String, Object> tableInfo = new LinkedHashMap<>();
                    tableInfo.put("tableName", tableName);
                    tableInfo.put("rowCount", countRowsSafe(conn, tableName));
                    tableInfo.put("columns", getColumns(meta, catalog, schemaPattern, tableName));
                    tableInfo.put("primaryKeys", getPrimaryKeys(meta, catalog, schemaPattern, tableName));
                    tables.add(tableInfo);

                    foreignKeys.addAll(getForeignKeys(meta, catalog, schemaPattern, tableName));
                }
            }

            if (isMySql(meta)) {
                views = fetchInformationSchemaRows(conn,
                    "SELECT TABLE_NAME AS name, VIEW_DEFINITION AS definition FROM information_schema.VIEWS WHERE TABLE_SCHEMA = DATABASE() ORDER BY TABLE_NAME");
                triggers = fetchInformationSchemaRows(conn,
                    "SELECT TRIGGER_NAME AS name, EVENT_MANIPULATION AS event, EVENT_OBJECT_TABLE AS table_name, ACTION_TIMING AS timing FROM information_schema.TRIGGERS WHERE TRIGGER_SCHEMA = DATABASE() ORDER BY TRIGGER_NAME");
                procedures = fetchInformationSchemaRows(conn,
                    "SELECT ROUTINE_NAME AS name, ROUTINE_TYPE AS type, CREATED AS created FROM information_schema.ROUTINES WHERE ROUTINE_SCHEMA = DATABASE() ORDER BY ROUTINE_TYPE, ROUTINE_NAME");
                indexes = fetchInformationSchemaRows(conn,
                    "SELECT TABLE_NAME AS table_name, INDEX_NAME AS index_name, COLUMN_NAME AS column_name, INDEX_TYPE AS index_type, NON_UNIQUE AS non_unique FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() ORDER BY TABLE_NAME, INDEX_NAME, SEQ_IN_INDEX");
            }

            metricsTracker.recordQuery("DbmsInspectorJdbcDao.getSchemaMetadata", "DatabaseMetaData + information_schema", System.currentTimeMillis() - start);
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC Metadata error: " + ex.getMessage(), ex);
        }

        schema.put("tables", tables);
        schema.put("foreignKeys", foreignKeys);
        schema.put("views", views);
        schema.put("triggers", triggers);
        schema.put("procedures", procedures);
        schema.put("indexes", indexes);
        return schema;
    }

    public Map<String, Object> callSalesDashboardProcedure() {
        long start = System.currentTimeMillis();
        try (Connection conn = connectionManager.getConnection()) {
            if (!isMySql(conn.getMetaData())) {
                return queryDashboardFallback(conn, start);
            }
            String call = "{call sp_get_sales_dashboard()}";
            try (CallableStatement cs = conn.prepareCall(call);
                 ResultSet rs = cs.executeQuery()) {
                Map<String, Object> row = new LinkedHashMap<>();
                if (rs.next()) {
                    ResultSetMetaData md = rs.getMetaData();
                    for (int i = 1; i <= md.getColumnCount(); i++) {
                        row.put(md.getColumnLabel(i), rs.getObject(i));
                    }
                }
                row.put("executedVia", "JDBC CallableStatement: {call sp_get_sales_dashboard()}");
                metricsTracker.recordProcedure("sp_get_sales_dashboard", call, System.currentTimeMillis() - start);
                return row;
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC Stored Procedure error: " + ex.getMessage(), ex);
        }
    }

    public Map<String, Object> callRestockProcedure(long bookId, int addQty) {
        long start = System.currentTimeMillis();
        String call = "{call sp_restock_book(?, ?)}";
        try (Connection conn = connectionManager.getConnection();
             CallableStatement cs = conn.prepareCall(call)) {
            cs.setLong(1, bookId);
            cs.setInt(2, addQty);
            try (ResultSet rs = cs.executeQuery()) {
                Map<String, Object> result = new LinkedHashMap<>();
                if (rs.next()) {
                    result.put("id", rs.getLong("id"));
                    result.put("title", rs.getString("title"));
                    result.put("stockQuantity", rs.getInt("stock_quantity"));
                    result.put("updatedAt", rs.getTimestamp("updated_at"));
                }
                result.put("executedVia", "JDBC CallableStatement: {call sp_restock_book(?, ?)}");
                metricsTracker.recordProcedure("sp_restock_book", call, System.currentTimeMillis() - start);
                return result;
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC Restock Procedure error: " + ex.getMessage(), ex);
        }
    }

    public Map<String, Object> validateCouponViaProcedure(String code, BigDecimal subtotal) {
        long start = System.currentTimeMillis();
        try (Connection conn = connectionManager.getConnection()) {
            if (!isMySql(conn.getMetaData())) {
                return Map.of("valid", false, "discount", BigDecimal.ZERO, "message", "Stored procedure requires MySQL");
            }
            String call = "{call sp_validate_coupon(?, ?, ?, ?, ?)}";
            try (CallableStatement cs = conn.prepareCall(call)) {
                cs.setString(1, code);
                cs.setBigDecimal(2, subtotal);
                cs.registerOutParameter(3, Types.TINYINT);
                cs.registerOutParameter(4, Types.DECIMAL);
                cs.registerOutParameter(5, Types.VARCHAR);
                cs.execute();

                boolean valid = cs.getInt(3) == 1;
                BigDecimal discount = cs.getBigDecimal(4);
                String message = cs.getString(5);
                metricsTracker.recordProcedure("sp_validate_coupon", call, System.currentTimeMillis() - start);

                Map<String, Object> result = new LinkedHashMap<>();
                result.put("code", code.toUpperCase());
                result.put("valid", valid);
                result.put("discount", discount != null ? discount : BigDecimal.ZERO);
                result.put("message", message);
                result.put("executedVia", "JDBC CallableStatement OUT Params");
                return result;
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC Coupon Procedure error: " + ex.getMessage(), ex);
        }
    }

    public Map<String, Object> callGenerateReorderAlertsProcedure() {
        long start = System.currentTimeMillis();
        try (Connection conn = connectionManager.getConnection()) {
            if (!isMySql(conn.getMetaData())) {
                return Map.of("alerts_generated", 0, "executedVia", "Cursor Stored Procedure requires MySQL");
            }
            String call = "{call sp_generate_reorder_alerts()}";
            try (CallableStatement cs = conn.prepareCall(call);
                 ResultSet rs = cs.executeQuery()) {
                Map<String, Object> row = new LinkedHashMap<>();
                if (rs.next()) {
                    row.put("alerts_generated", rs.getInt("alerts_generated"));
                    row.put("refreshed_at", rs.getTimestamp("refreshed_at"));
                }
                row.put("executedVia", "JDBC CallableStatement (MySQL CURSOR): {call sp_generate_reorder_alerts()}");
                metricsTracker.recordProcedure("sp_generate_reorder_alerts", call, System.currentTimeMillis() - start);
                return row;
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC Cursor Procedure error: " + ex.getMessage(), ex);
        }
    }

    /**
     * Demonstrates ACID Transaction Savepoints & Partial Rollback using java.sql.Savepoint.
     * Leaves the database unmodified after cleanup rollback while returning exact step verification counts.
     */
    public Map<String, Object> demonstrateAcidSavepoint() {
        long start = System.currentTimeMillis();
        List<String> steps = new ArrayList<>();
        Connection conn = null;
        try {
            conn = connectionManager.getConnection();
            conn.setAutoCommit(false);
            long beforeCount = countRowsSafe(conn, "books");
            steps.add("1. Started transaction (autocommit=false). Initial books count = " + beforeCount);

            String insertSql = "INSERT INTO books (title, author, isbn, price, stock_quantity, genre, rating, review_count, sold_count, featured, active, new_arrival, best_seller) VALUES (?, ?, ?, ?, ?, ?, 0.0, 0, 0, 0, 1, 0, 0)";
            try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                ps.setString(1, "__SAVEPOINT_DEMO_1__");
                ps.setString(2, "DBMS Verifier");
                ps.setString(3, "SP-DEMO-1-" + System.currentTimeMillis());
                ps.setBigDecimal(4, new BigDecimal("100.00"));
                ps.setInt(5, 10);
                ps.setString(6, "Technology");
                ps.executeUpdate();
            }
            long afterFirstInsert = countRowsSafe(conn, "books");
            steps.add("2. Inserted Book #1 inside TX. Uncommitted books count = " + afterFirstInsert);

            Savepoint checkpoint = conn.setSavepoint("BOOKSTORE_TX_SAVEPOINT");
            steps.add("3. Created JDBC Savepoint 'BOOKSTORE_TX_SAVEPOINT'");

            try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                ps.setString(1, "__SAVEPOINT_DEMO_2__");
                ps.setString(2, "DBMS Verifier");
                ps.setString(3, "SP-DEMO-2-" + System.currentTimeMillis());
                ps.setBigDecimal(4, new BigDecimal("200.00"));
                ps.setInt(5, 20);
                ps.setString(6, "Technology");
                ps.executeUpdate();
            }
            long afterSecondInsert = countRowsSafe(conn, "books");
            steps.add("4. Inserted Book #2 inside TX. Uncommitted books count = " + afterSecondInsert);

            conn.rollback(checkpoint);
            long afterSavepointRollback = countRowsSafe(conn, "books");
            steps.add("5. Executed conn.rollback(savepoint). Book #2 rolled back; Book #1 preserved! Count = " + afterSavepointRollback);

            conn.rollback();
            long afterFullRollback = countRowsSafe(conn, "books");
            steps.add("6. Executed final demo cleanup conn.rollback(). Clean books count = " + afterFullRollback);

            metricsTracker.recordRollback("DbmsInspectorJdbcDao.demonstrateAcidSavepoint", "Savepoint partial rollback + clean demo rollback");

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("protocol", "JDBC java.sql.Savepoint");
            result.put("durationMs", System.currentTimeMillis() - start);
            result.put("beforeCount", beforeCount);
            result.put("afterFirstInsert", afterFirstInsert);
            result.put("afterSecondInsert", afterSecondInsert);
            result.put("afterSavepointRollback", afterSavepointRollback);
            result.put("afterCleanupRollback", afterFullRollback);
            result.put("savepointVerified", afterSavepointRollback == afterFirstInsert && afterFullRollback == beforeCount);
            result.put("trace", steps);
            return result;
        } catch (SQLException ex) {
            if (conn != null) {
                try { conn.rollback(); } catch (SQLException ignored) {}
            }
            throw new RuntimeException("JDBC Savepoint demo error: " + ex.getMessage(), ex);
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException ignored) {}
            }
        }
    }

    public Map<String, Object> queryNamedView(String viewName) {
        if (!ALLOWED_VIEWS.contains(viewName)) {
            throw new IllegalArgumentException("Unsupported DBMS view: " + viewName);
        }
        String sql = "SELECT * FROM " + viewName + (viewName.equals("inventory_audit_log") ? " ORDER BY changed_at DESC LIMIT 50" : " LIMIT 100");
        long start = System.currentTimeMillis();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            ResultSetMetaData md = rs.getMetaData();
            int colCount = md.getColumnCount();
            List<String> columns = new ArrayList<>();
            for (int i = 1; i <= colCount; i++) {
                columns.add(md.getColumnLabel(i));
            }
            List<Map<String, Object>> rows = new ArrayList<>();
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= colCount; i++) {
                    row.put(columns.get(i - 1), rs.getObject(i));
                }
                rows.add(row);
            }
            metricsTracker.recordQuery("DbmsInspectorJdbcDao.queryNamedView", sql, System.currentTimeMillis() - start);
            return Map.of(
                "viewName", viewName,
                "protocol", "JDBC",
                "columns", columns,
                "rowCount", rows.size(),
                "rows", rows
            );
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error querying view " + viewName + ": " + ex.getMessage(), ex);
        }
    }

    private List<Map<String, Object>> getColumns(DatabaseMetaData meta, String catalog, String schema, String tableName) throws SQLException {
        List<Map<String, Object>> cols = new ArrayList<>();
        try (ResultSet rs = meta.getColumns(catalog, schema, tableName, "%")) {
            while (rs.next()) {
                Map<String, Object> col = new LinkedHashMap<>();
                col.put("name", rs.getString("COLUMN_NAME"));
                col.put("type", rs.getString("TYPE_NAME"));
                col.put("size", rs.getInt("COLUMN_SIZE"));
                col.put("nullable", "YES".equalsIgnoreCase(rs.getString("IS_NULLABLE")));
                cols.add(col);
            }
        }
        return cols;
    }

    private List<String> getPrimaryKeys(DatabaseMetaData meta, String catalog, String schema, String tableName) throws SQLException {
        List<String> pks = new ArrayList<>();
        try (ResultSet rs = meta.getPrimaryKeys(catalog, schema, tableName)) {
            while (rs.next()) {
                pks.add(rs.getString("COLUMN_NAME"));
            }
        }
        return pks;
    }

    private List<Map<String, Object>> getForeignKeys(DatabaseMetaData meta, String catalog, String schema, String tableName) throws SQLException {
        List<Map<String, Object>> fks = new ArrayList<>();
        try (ResultSet rs = meta.getImportedKeys(catalog, schema, tableName)) {
            while (rs.next()) {
                Map<String, Object> fk = new LinkedHashMap<>();
                fk.put("constraintName", rs.getString("FK_NAME"));
                fk.put("fromTable", rs.getString("FKTABLE_NAME"));
                fk.put("fromColumn", rs.getString("FKCOLUMN_NAME"));
                fk.put("toTable", rs.getString("PKTABLE_NAME"));
                fk.put("toColumn", rs.getString("PKCOLUMN_NAME"));
                fks.add(fk);
            }
        }
        return fks;
    }

    private List<Map<String, Object>> fetchInformationSchemaRows(Connection conn, String sql) throws SQLException {
        List<Map<String, Object>> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            ResultSetMetaData md = rs.getMetaData();
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= md.getColumnCount(); i++) {
                    row.put(md.getColumnLabel(i), rs.getObject(i));
                }
                list.add(row);
            }
        }
        return list;
    }

    private long countRowsSafe(Connection conn, String tableName) {
        if (!tableName.matches("[A-Za-z0-9_]+")) return 0L;
        try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM " + tableName);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getLong(1) : 0L;
        } catch (SQLException ex) {
            return 0L;
        }
    }

    private Map<String, Object> queryDashboardFallback(Connection conn, long start) throws SQLException {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("total_active_books", countRowsSafe(conn, "books"));
        row.put("total_users", countRowsSafe(conn, "users"));
        row.put("total_orders", countRowsSafe(conn, "orders"));
        row.put("total_reviews", countRowsSafe(conn, "reviews"));
        row.put("executedVia", "JDBC SQL Fallback (Non-MySQL)");
        metricsTracker.recordQuery("dashboardFallback", "COUNT(*) summary", System.currentTimeMillis() - start);
        return row;
    }

    private boolean isMySql(DatabaseMetaData meta) throws SQLException {
        return meta.getDatabaseProductName().toLowerCase().contains("mysql");
    }
}
