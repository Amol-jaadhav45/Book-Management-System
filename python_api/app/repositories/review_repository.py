import time
from typing import Any, Dict, List
from app.odbc.connection import get_odbc_connection, rows_to_dicts
from app.odbc.metrics import odbc_metrics


class ReviewOdbcRepository:
    """Book reviews CRUD over ODBC (auto-triggers MySQL rating sync trigger)."""

    def list_for_book(self, book_id: int) -> List[Dict[str, Any]]:
        sql = """
            SELECT r.id, r.rating, r.title, r.comment, r.verified, r.helpful_count AS helpfulCount,
                   r.created_at AS createdAt, CONCAT(u.first_name, ' ', u.last_name) AS authorName
            FROM reviews r
            JOIN users u ON u.id = r.user_id
            WHERE r.book_id = ?
            ORDER BY r.created_at DESC
        """
        start = time.perf_counter()
        with get_odbc_connection() as conn:
            cur = conn.cursor()
            cur.execute(sql, (book_id,))
            rows = rows_to_dicts(cur)
        odbc_metrics.record_query("ReviewOdbcRepository.list_for_book", sql, (time.perf_counter() - start) * 1000)
        return rows

    def create(self, user_id: int, book_id: int, rating: int, title: str, comment: str) -> Dict[str, Any]:
        if rating < 1 or rating > 5:
            raise ValueError("Rating must be between 1 and 5")
        sql = "INSERT INTO reviews (user_id, book_id, rating, title, comment, verified) VALUES (?, ?, ?, ?, ?, 1)"
        start = time.perf_counter()
        with get_odbc_connection(autocommit=False) as conn:
            cur = conn.cursor()
            cur.execute(sql, (user_id, book_id, rating, title.strip(), comment.strip()))
            cur.execute("SELECT LAST_INSERT_ID()")
            rev_id = int(cur.fetchone()[0])
            conn.commit()
        odbc_metrics.record_query("ReviewOdbcRepository.create", "INSERT INTO reviews ...", (time.perf_counter() - start) * 1000)
        return {"id": rev_id, "message": "Review added via ODBC"}
