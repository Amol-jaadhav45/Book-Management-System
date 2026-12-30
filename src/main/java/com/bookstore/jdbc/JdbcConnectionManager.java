package com.bookstore.jdbc;

import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Central JDBC Connection & Pool Manager.
 * Provides raw java.sql.Connection access, health diagnostics, and HikariCP metrics.
 */
@Component
public class JdbcConnectionManager {

    private final DataSource dataSource;
    private final JdbcMetricsTracker metricsTracker;

    public JdbcConnectionManager(DataSource dataSource, JdbcMetricsTracker metricsTracker) {
        this.dataSource = dataSource;
        this.metricsTracker = metricsTracker;
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public Map<String, Object> getConnectionDiagnostics() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("protocol", "JDBC (Java Database Connectivity)");
        long start = System.currentTimeMillis();

        try (Connection conn = dataSource.getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            long pingMs;
            try (PreparedStatement ps = conn.prepareStatement("SELECT 1");
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
                pingMs = System.currentTimeMillis() - start;
            }
            metricsTracker.recordQuery("JDBC_HEALTH_CHECK", "SELECT 1", pingMs);

            status.put("connected", true);
            status.put("pingMs", pingMs);
            status.put("driverName", meta.getDriverName());
            status.put("driverVersion", meta.getDriverVersion());
            status.put("jdbcSpecVersion", meta.getJDBCMajorVersion() + "." + meta.getJDBCMinorVersion());
            status.put("databaseProduct", meta.getDatabaseProductName());
            status.put("databaseVersion", meta.getDatabaseProductVersion());
            status.put("catalog", conn.getCatalog());
            status.put("jdbcUrl", sanitizeJdbcUrl(meta.getURL()));
            status.put("username", meta.getUserName());
            status.put("autoCommitDefault", conn.getAutoCommit());
            status.put("transactionIsolation", isolationName(conn.getTransactionIsolation()));
        } catch (SQLException ex) {
            status.put("connected", false);
            status.put("error", ex.getMessage());
            status.put("sqlState", ex.getSQLState());
        }

        status.put("pool", getPoolStats());
        status.put("metrics", metricsTracker.snapshot());
        return status;
    }

    public Map<String, Object> getPoolStats() {
        Map<String, Object> pool = new LinkedHashMap<>();
        if (dataSource instanceof HikariDataSource hikari) {
            pool.put("poolName", hikari.getPoolName());
            pool.put("maxPoolSize", hikari.getMaximumPoolSize());
            pool.put("minIdle", hikari.getMinimumIdle());
            HikariPoolMXBean mx = hikari.getHikariPoolMXBean();
            if (mx != null) {
                pool.put("activeConnections", mx.getActiveConnections());
                pool.put("idleConnections", mx.getIdleConnections());
                pool.put("totalConnections", mx.getTotalConnections());
                pool.put("threadsAwaitingConnection", mx.getThreadsAwaitingConnection());
            }
        }
        return pool;
    }

    private String sanitizeJdbcUrl(String url) {
        if (url == null) return "";
        return url.replaceAll("(?i)(password=)[^&;]+", "$1***");
    }

    private String isolationName(int level) {
        return switch (level) {
            case Connection.TRANSACTION_READ_UNCOMMITTED -> "READ_UNCOMMITTED";
            case Connection.TRANSACTION_READ_COMMITTED -> "READ_COMMITTED";
            case Connection.TRANSACTION_REPEATABLE_READ -> "REPEATABLE_READ";
            case Connection.TRANSACTION_SERIALIZABLE -> "SERIALIZABLE";
            default -> "NONE";
        };
    }
}
