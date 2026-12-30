import re
import time
from typing import Any, Dict, List
from app.odbc.connection import get_odbc_connection, rows_to_dicts, serialize_value
from app.odbc.metrics import odbc_metrics

ALLOWED_VIEWS = {
    "vw_book_catalog_summary",
    "vw_order_details",
    "vw_genre_analytics",
    "vw_low_stock_books",
    "vw_book_sales_ranking",
    "vw_customer_spending_analytics",
    "inventory_audit_log",
    "order_status_audit",
    "reorder_alerts",
}

FORBIDDEN_SQL_PATTERN = re.compile(
    r"\b(INSERT|UPDATE|DELETE|DROP|ALTER|TRUNCATE|CREATE|REPLACE|GRANT|REVOKE|SET|CALL|EXEC|INTO\s+OUTFILE)\b",
    re.IGNORECASE,
)


class DbmsOdbcRepository:
    """ODBC Catalog Inspector, SQL Views, Stored Procedures, and Read-Only Explorer."""

    def get_schema_metadata(self) -> Dict[str, Any]:
        start = time.perf_counter()
        tables: List[Dict[str, Any]] = []
        views: List[Dict[str, Any]] = []
        triggers: List[Dict[str, Any]] = []
        procedures: List[Dict[str, Any]] = []

        with get_odbc_connection() as conn:
            cur = conn.cursor()
            # ODBC standard catalog API: cursor.tables() & cursor.columns()
            for t in cur.tables(tableType="TABLE").fetchall():
                table_name = t.table_name
                if not re.match(r"^[A-Za-z0-9_]+$", table_name):
                    continue
                cols = []
                for c in cur.columns(table=table_name).fetchall():
                    cols.append({
                        "name": c.column_name,
                        "type": c.type_name,
                        "size": c.column_size,
                        "nullable": bool(c.nullable),
                    })
                cur.execute(f"SELECT COUNT(*) FROM `{table_name}`")
                row_count = int(cur.fetchone()[0])
                tables.append({"tableName": table_name, "rowCount": row_count, "columns": cols})

            cur.execute("SELECT TABLE_NAME AS name, VIEW_DEFINITION AS definition FROM information_schema.VIEWS WHERE TABLE_SCHEMA = DATABASE() ORDER BY TABLE_NAME")
            views = rows_to_dicts(cur)

            cur.execute("SELECT TRIGGER_NAME AS name, EVENT_MANIPULATION AS event, EVENT_OBJECT_TABLE AS table_name, ACTION_TIMING AS timing FROM information_schema.TRIGGERS WHERE TRIGGER_SCHEMA = DATABASE() ORDER BY TRIGGER_NAME")
            triggers = rows_to_dicts(cur)

            cur.execute("SELECT ROUTINE_NAME AS name, ROUTINE_TYPE AS type, CREATED AS created FROM information_schema.ROUTINES WHERE ROUTINE_SCHEMA = DATABASE() ORDER BY ROUTINE_TYPE, ROUTINE_NAME")
            procedures = rows_to_dicts(cur)

            cur.execute("SELECT TABLE_NAME AS table_name, INDEX_NAME AS index_name, COLUMN_NAME AS column_name, INDEX_TYPE AS index_type, NON_UNIQUE AS non_unique FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() ORDER BY TABLE_NAME, INDEX_NAME, SEQ_IN_INDEX")
            indexes = rows_to_dicts(cur)

        odbc_metrics.record_query("DbmsOdbcRepository.get_schema_metadata", "ODBC cursor.tables() + cursor.columns()", (time.perf_counter() - start) * 1000)
        return {
            "protocol": "ODBC",
            "tables": tables,
            "views": views,
            "triggers": triggers,
            "procedures": procedures,
            "indexes": indexes,
        }

    def query_view(self, view_name: str) -> Dict[str, Any]:
        if view_name not in ALLOWED_VIEWS:
            raise ValueError(f"Unsupported view name: {view_name}")
        sql = f"SELECT * FROM `{view_name}`"
        if view_name == "inventory_audit_log":
            sql += " ORDER BY changed_at DESC LIMIT 50"
        else:
            sql += " LIMIT 100"

        start = time.perf_counter()
        with get_odbc_connection() as conn:
            cur = conn.cursor()
            cur.execute(sql)
            columns = [d[0] for d in cur.description] if cur.description else []
            rows = rows_to_dicts(cur)
        odbc_metrics.record_query("DbmsOdbcRepository.query_view", sql, (time.perf_counter() - start) * 1000)
        return {
            "viewName": view_name,
            "protocol": "ODBC",
            "columns": columns,
            "rowCount": len(rows),
            "rows": rows,
        }

    def call_sales_dashboard(self) -> Dict[str, Any]:
        sql = "CALL sp_get_sales_dashboard()"
        start = time.perf_counter()
        with get_odbc_connection() as conn:
            cur = conn.cursor()
            cur.execute(sql)
            rows = rows_to_dicts(cur)
        odbc_metrics.record_procedure("sp_get_sales_dashboard", sql, (time.perf_counter() - start) * 1000)
        data = rows[0] if rows else {}
        data["executedVia"] = "Python ODBC: CALL sp_get_sales_dashboard()"
        return data

    def call_restock_book(self, book_id: int, qty: int) -> Dict[str, Any]:
        sql = "CALL sp_restock_book(?, ?)"
        start = time.perf_counter()
        with get_odbc_connection(autocommit=False) as conn:
            cur = conn.cursor()
            cur.execute(sql, (book_id, qty))
            rows = rows_to_dicts(cur)
            conn.commit()
        odbc_metrics.record_procedure("sp_restock_book", sql, (time.perf_counter() - start) * 1000)
        data = rows[0] if rows else {}
        data["executedVia"] = "Python ODBC: CALL sp_restock_book(?, ?)"
        return data

    def validate_coupon(self, code: str, subtotal: float) -> Dict[str, Any]:
        start = time.perf_counter()
        with get_odbc_connection() as conn:
            cur = conn.cursor()
            cur.execute("CALL sp_validate_coupon(?, ?, @v_valid, @v_disc, @v_msg)", (code, subtotal))
            cur.execute("SELECT @v_valid AS valid, @v_disc AS discount, @v_msg AS message")
            row = rows_to_dicts(cur)[0]
        odbc_metrics.record_procedure("sp_validate_coupon", "CALL sp_validate_coupon(...)", (time.perf_counter() - start) * 1000)
        return {
            "code": code.upper(),
            "valid": bool(row.get("valid")),
            "discount": float(row.get("discount") or 0),
            "message": row.get("message"),
            "executedVia": "Python ODBC Stored Procedure OUT Vars",
        }

    def call_generate_reorder_alerts(self) -> Dict[str, Any]:
        sql = "CALL sp_generate_reorder_alerts()"
        start = time.perf_counter()
        with get_odbc_connection(autocommit=False) as conn:
            cur = conn.cursor()
            cur.execute(sql)
            rows = rows_to_dicts(cur)
            conn.commit()
        odbc_metrics.record_procedure("sp_generate_reorder_alerts", sql, (time.perf_counter() - start) * 1000)
        data = rows[0] if rows else {}
        data["executedVia"] = "Python ODBC (MySQL CURSOR): CALL sp_generate_reorder_alerts()"
        return data

    def explain_readonly_sql(self, sql_text: str) -> Dict[str, Any]:
        cleaned = self._validate_readonly_sql(sql_text)
        explain_sql = f"EXPLAIN {cleaned}"
        start = time.perf_counter()
        with get_odbc_connection() as conn:
            cur = conn.cursor()
            cur.execute(explain_sql)
            columns = [d[0] for d in cur.description] if cur.description else []
            rows = rows_to_dicts(cur)
        duration_ms = round((time.perf_counter() - start) * 1000, 2)
        odbc_metrics.record_query("DbmsOdbcRepository.explain_readonly_sql", explain_sql[:120], duration_ms)
        return {
            "protocol": "ODBC EXPLAIN",
            "durationMs": duration_ms,
            "columns": columns,
            "rowCount": len(rows),
            "rows": rows,
        }

    def _validate_readonly_sql(self, sql_text: str) -> str:
        cleaned = sql_text.strip().rstrip(";")
        if not cleaned:
            raise ValueError("SQL query cannot be empty")
        if ";" in cleaned:
            raise ValueError("Multiple SQL statements are not allowed")
        upper = cleaned.upper()
        if not (upper.startswith("SELECT ") or upper.startswith("SHOW ") or upper.startswith("DESCRIBE ") or upper.startswith("EXPLAIN ")):
            raise ValueError("Only read-only SELECT, SHOW, DESCRIBE, or EXPLAIN queries are permitted in DBMS Explorer")
        if FORBIDDEN_SQL_PATTERN.search(cleaned):
            raise ValueError("Potentially mutating SQL keyword detected and blocked")
        return cleaned

    def run_safe_readonly_sql(self, sql_text: str) -> Dict[str, Any]:
        cleaned = self._validate_readonly_sql(sql_text)

        start = time.perf_counter()
        with get_odbc_connection() as conn:
            cur = conn.cursor()
            cur.execute(cleaned)
            columns = [d[0] for d in cur.description] if cur.description else []
            raw_rows = cur.fetchmany(100)
            rows = [
                {columns[i]: serialize_value(r[i]) for i in range(len(columns))}
                for r in raw_rows
            ]
        duration_ms = round((time.perf_counter() - start) * 1000, 2)
        odbc_metrics.record_query("DbmsOdbcRepository.run_safe_readonly_sql", cleaned[:120], duration_ms)
        return {
            "protocol": "ODBC",
            "durationMs": duration_ms,
            "columns": columns,
            "rowCount": len(rows),
            "rows": rows,
        }
