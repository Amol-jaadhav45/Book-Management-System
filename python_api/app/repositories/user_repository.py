import time
from typing import Any, Dict, List, Optional
import bcrypt
from app.odbc.connection import get_odbc_connection, rows_to_dicts
from app.odbc.metrics import odbc_metrics


def _to_api_user(row: Dict[str, Any]) -> Dict[str, Any]:
    first = row.get("first_name") or ""
    last = row.get("last_name") or ""
    return {
        "id": row["id"],
        "firstName": first,
        "lastName": last,
        "name": f"{first} {last}".strip(),
        "email": row["email"],
        "phone": row.get("phone") or "",
        "role": row.get("role", "ROLE_USER"),
        "active": bool(row.get("active", True)),
        "createdAt": row.get("created_at"),
        "lastLogin": row.get("last_login"),
    }


class UserOdbcRepository:
    """User CRUD & authentication repository executed via ODBC."""

    def register(self, first_name: str, last_name: str, email: str, password: str, phone: str = "") -> Dict[str, Any]:
        check_sql = "SELECT id FROM users WHERE email = ?"
        insert_sql = """
            INSERT INTO users (first_name, last_name, email, password, phone, role, active, email_verified)
            VALUES (?, ?, ?, ?, ?, 'ROLE_USER', 1, 1)
        """
        hashed = bcrypt.hashpw(password.encode("utf-8"), bcrypt.gensalt(rounds=10)).decode("utf-8")

        start = time.perf_counter()
        with get_odbc_connection(autocommit=False) as conn:
            cur = conn.cursor()
            cur.execute(check_sql, (email.strip().lower(),))
            if cur.fetchone():
                raise ValueError(f"Email already registered: {email}")
            cur.execute(insert_sql, (first_name.strip(), last_name.strip(), email.strip().lower(), hashed, phone or None))
            cur.execute("SELECT LAST_INSERT_ID()")
            user_id = int(cur.fetchone()[0])
            conn.commit()
        odbc_metrics.record_query("UserOdbcRepository.register", "INSERT INTO users ...", (time.perf_counter() - start) * 1000)
        user = self.find_by_id(user_id)
        if not user:
            raise RuntimeError("Failed to retrieve created user")
        return user

    def authenticate(self, email: str, password: str) -> Optional[Dict[str, Any]]:
        sql = "SELECT * FROM users WHERE email = ? AND active = 1"
        start = time.perf_counter()
        with get_odbc_connection(autocommit=False) as conn:
            cur = conn.cursor()
            cur.execute(sql, (email.strip().lower(),))
            rows = rows_to_dicts(cur)
            if not rows:
                return None
            row = rows[0]
            stored_hash = (row.get("password") or "").encode("utf-8")
            if not bcrypt.checkpw(password.encode("utf-8"), stored_hash):
                return None
            cur.execute("UPDATE users SET last_login = CURRENT_TIMESTAMP WHERE id = ?", (row["id"],))
            conn.commit()
        odbc_metrics.record_query("UserOdbcRepository.authenticate", sql, (time.perf_counter() - start) * 1000)
        return _to_api_user(row)

    def find_by_id(self, user_id: int) -> Optional[Dict[str, Any]]:
        sql = "SELECT * FROM users WHERE id = ?"
        start = time.perf_counter()
        with get_odbc_connection() as conn:
            cur = conn.cursor()
            cur.execute(sql, (user_id,))
            rows = rows_to_dicts(cur)
        odbc_metrics.record_query("UserOdbcRepository.find_by_id", sql, (time.perf_counter() - start) * 1000)
        return _to_api_user(rows[0]) if rows else None

    def list_users(self) -> List[Dict[str, Any]]:
        sql = "SELECT id, first_name, last_name, email, phone, role, active, created_at, last_login FROM users ORDER BY id ASC"
        start = time.perf_counter()
        with get_odbc_connection() as conn:
            cur = conn.cursor()
            cur.execute(sql)
            rows = [_to_api_user(r) for r in rows_to_dicts(cur)]
        odbc_metrics.record_query("UserOdbcRepository.list_users", sql, (time.perf_counter() - start) * 1000)
        return rows
