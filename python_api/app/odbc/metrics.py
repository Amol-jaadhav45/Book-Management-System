from datetime import datetime, timezone
from collections import deque
from threading import Lock
from typing import Any, Dict, List


class OdbcMetricsTracker:
    """Thread-safe tracker for ODBC SQL executions, stored procedures, and transactions."""

    def __init__(self, max_logs: int = 20):
        self._lock = Lock()
        self._total_queries = 0
        self._total_procedures = 0
        self._committed_tx = 0
        self._rolled_back_tx = 0
        self._total_latency_ms = 0.0
        self._recent_logs: deque[Dict[str, Any]] = deque(maxlen=max_logs)

    def record_query(self, operation: str, sql_summary: str, duration_ms: float) -> None:
        with self._lock:
            self._total_queries += 1
            self._total_latency_ms += duration_ms
            self._push("QUERY", operation, sql_summary, duration_ms)

    def record_procedure(self, operation: str, sql_summary: str, duration_ms: float) -> None:
        with self._lock:
            self._total_procedures += 1
            self._total_latency_ms += duration_ms
            self._push("STORED_PROCEDURE", operation, sql_summary, duration_ms)

    def record_commit(self, operation: str, duration_ms: float) -> None:
        with self._lock:
            self._committed_tx += 1
            self._total_latency_ms += duration_ms
            self._push("TX_COMMIT", operation, "ODBC ACID Transaction Committed", duration_ms)

    def record_rollback(self, operation: str, reason: str) -> None:
        with self._lock:
            self._rolled_back_tx += 1
            self._push("TX_ROLLBACK", operation, reason, 0.0)

    def _push(self, kind: str, operation: str, sql_summary: str, duration_ms: float) -> None:
        self._recent_logs.appendleft({
            "timestamp": datetime.now(timezone.utc).isoformat(),
            "protocol": "ODBC",
            "kind": kind,
            "operation": operation,
            "sql": sql_summary,
            "durationMs": round(duration_ms, 2),
        })

    def snapshot(self) -> Dict[str, Any]:
        with self._lock:
            count = self._total_queries + self._total_procedures
            avg = round(self._total_latency_ms / count, 2) if count > 0 else 0.0
            return {
                "totalQueries": self._total_queries,
                "totalProcedures": self._total_procedures,
                "committedTransactions": self._committed_tx,
                "rolledBackTransactions": self._rolled_back_tx,
                "avgLatencyMs": avg,
                "recentLogs": list(self._recent_logs),
            }


odbc_metrics = OdbcMetricsTracker()
