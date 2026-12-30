package com.bookstore.jdbc;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tracks real-time JDBC execution metrics and recent SQL queries for the DBMS Console.
 */
@Component
public class JdbcMetricsTracker {

    private final AtomicLong totalQueries = new AtomicLong(0);
    private final AtomicLong totalProcedures = new AtomicLong(0);
    private final AtomicLong committedTransactions = new AtomicLong(0);
    private final AtomicLong rolledBackTransactions = new AtomicLong(0);
    private final AtomicLong totalLatencyMs = new AtomicLong(0);
    private final ConcurrentLinkedDeque<Map<String, Object>> recentLogs = new ConcurrentLinkedDeque<>();
    private static final int MAX_LOGS = 20;

    public void recordQuery(String operation, String sqlSummary, long durationMs) {
        totalQueries.incrementAndGet();
        totalLatencyMs.addAndGet(durationMs);
        pushLog("QUERY", operation, sqlSummary, durationMs);
    }

    public void recordProcedure(String operation, String sqlSummary, long durationMs) {
        totalProcedures.incrementAndGet();
        totalLatencyMs.addAndGet(durationMs);
        pushLog("STORED_PROCEDURE", operation, sqlSummary, durationMs);
    }

    public void recordCommit(String operation, long durationMs) {
        committedTransactions.incrementAndGet();
        totalLatencyMs.addAndGet(durationMs);
        pushLog("TX_COMMIT", operation, "ACID Transaction Committed", durationMs);
    }

    public void recordRollback(String operation, String reason) {
        rolledBackTransactions.incrementAndGet();
        pushLog("TX_ROLLBACK", operation, reason, 0);
    }

    private void pushLog(String kind, String operation, String sqlSummary, long durationMs) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("timestamp", Instant.now().toString());
        entry.put("protocol", "JDBC");
        entry.put("kind", kind);
        entry.put("operation", operation);
        entry.put("sql", sqlSummary);
        entry.put("durationMs", durationMs);
        recentLogs.addFirst(entry);
        while (recentLogs.size() > MAX_LOGS) {
            recentLogs.pollLast();
        }
    }

    public Map<String, Object> snapshot() {
        long count = totalQueries.get() + totalProcedures.get();
        double avgMs = count > 0 ? Math.round(((double) totalLatencyMs.get() / count) * 100.0) / 100.0 : 0.0;
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("totalQueries", totalQueries.get());
        map.put("totalProcedures", totalProcedures.get());
        map.put("committedTransactions", committedTransactions.get());
        map.put("rolledBackTransactions", rolledBackTransactions.get());
        map.put("avgLatencyMs", avgMs);
        List<Map<String, Object>> logs = new ArrayList<>(recentLogs);
        map.put("recentLogs", Collections.unmodifiableList(logs));
        return map;
    }
}
