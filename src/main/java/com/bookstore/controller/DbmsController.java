package com.bookstore.controller;

import com.bookstore.jdbc.DbmsInspectorJdbcDao;
import com.bookstore.jdbc.JdbcConnectionManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * DbmsController
 * Exposes live JDBC connection diagnostics, DatabaseMetaData schema inspection,
 * Stored Procedure execution, SQL View querying, and side-by-side JDBC vs Python ODBC comparison.
 */
@RestController
@RequestMapping("/api/dbms")
@CrossOrigin(origins = "*")
public class DbmsController {

    private final JdbcConnectionManager jdbcConnectionManager;
    private final DbmsInspectorJdbcDao dbmsInspectorJdbcDao;
    private final String pythonApiBaseUrl;
    private final RestClient restClient;

    public DbmsController(JdbcConnectionManager jdbcConnectionManager,
                          DbmsInspectorJdbcDao dbmsInspectorJdbcDao,
                          @Value("${python.api.base-url:http://localhost:5000}") String pythonApiBaseUrl) {
        this.jdbcConnectionManager = jdbcConnectionManager;
        this.dbmsInspectorJdbcDao = dbmsInspectorJdbcDao;
        this.pythonApiBaseUrl = pythonApiBaseUrl;
        this.restClient = RestClient.create();
    }

    @GetMapping("/jdbc/status")
    public ResponseEntity<Map<String, Object>> getJdbcStatus() {
        return ResponseEntity.ok(jdbcConnectionManager.getConnectionDiagnostics());
    }

    @GetMapping("/jdbc/schema")
    public ResponseEntity<Map<String, Object>> getJdbcSchema() {
        return ResponseEntity.ok(dbmsInspectorJdbcDao.getSchemaMetadata());
    }

    @GetMapping("/jdbc/dashboard")
    public ResponseEntity<Map<String, Object>> getJdbcDashboard() {
        return ResponseEntity.ok(dbmsInspectorJdbcDao.callSalesDashboardProcedure());
    }

    @GetMapping("/jdbc/views/{viewName}")
    public ResponseEntity<Map<String, Object>> queryView(@PathVariable String viewName) {
        return ResponseEntity.ok(dbmsInspectorJdbcDao.queryNamedView(viewName));
    }

    @PostMapping("/jdbc/restock")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> restockViaProcedure(@RequestBody Map<String, Object> payload) {
        long bookId = Long.parseLong(payload.get("bookId").toString());
        int qty = Integer.parseInt(payload.get("quantity").toString());
        return ResponseEntity.ok(dbmsInspectorJdbcDao.callRestockProcedure(bookId, qty));
    }

    @PostMapping("/jdbc/reorder-alerts")
    public ResponseEntity<Map<String, Object>> generateReorderAlerts() {
        return ResponseEntity.ok(dbmsInspectorJdbcDao.callGenerateReorderAlertsProcedure());
    }

    @PostMapping("/jdbc/acid-savepoint-demo")
    public ResponseEntity<Map<String, Object>> runSavepointDemo() {
        return ResponseEntity.ok(dbmsInspectorJdbcDao.demonstrateAcidSavepoint());
    }

    @GetMapping("/compare")
    public ResponseEntity<Map<String, Object>> compareJdbcAndOdbc() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("javaJdbc", jdbcConnectionManager.getConnectionDiagnostics());

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> pythonOdbc = restClient.get()
                    .uri(pythonApiBaseUrl + "/api/py/dbms/status")
                    .retrieve()
                    .body(Map.class);
            result.put("pythonOdbc", pythonOdbc);
        } catch (Exception ex) {
            Map<String, Object> offline = new LinkedHashMap<>();
            offline.put("connected", false);
            offline.put("protocol", "ODBC (Python pyodbc + MySQL Connector/ODBC)");
            offline.put("apiUrl", pythonApiBaseUrl);
            offline.put("error", "Python ODBC API unreachable: " + ex.getMessage());
            result.put("pythonOdbc", offline);
        }
        return ResponseEntity.ok(result);
    }
}
