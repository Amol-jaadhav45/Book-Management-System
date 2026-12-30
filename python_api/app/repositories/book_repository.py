import time
from typing import Any, Dict, List, Optional
from app.odbc.connection import get_odbc_connection, rows_to_dicts
from app.odbc.metrics import odbc_metrics

SORT_MAPPING = {
    "price_asc": "COALESCE(NULLIF(discounted_price, 0), price) ASC",
    "price_desc": "COALESCE(NULLIF(discounted_price, 0), price) DESC",
    "rating": "rating DESC",
    "newest": "created_at DESC",
    "title": "title ASC",
    "bestseller": "sold_count DESC",
}


def _to_api_book(row: Dict[str, Any]) -> Dict[str, Any]:
    price = float(row.get("price") or 0)
    disc = float(row["discounted_price"]) if row.get("discounted_price") is not None else None
    effective = disc if (disc is not None and disc > 0) else price
    discount_pct = round(((price - disc) / price) * 100) if (disc is not None and disc > 0 and price > 0) else 0
    return {
        "id": row["id"],
        "title": row["title"],
        "author": row["author"],
        "isbn": row.get("isbn"),
        "price": price,
        "discountedPrice": disc,
        "effectivePrice": effective,
        "discountPercentage": discount_pct,
        "stockQuantity": int(row.get("stock_quantity") or 0),
        "inStock": int(row.get("stock_quantity") or 0) > 0,
        "description": row.get("description"),
        "genre": row.get("genre"),
        "language": row.get("language"),
        "pages": row.get("pages"),
        "publisher": row.get("publisher"),
        "publishedDate": row.get("published_date"),
        "coverImageUrl": row.get("cover_image_url"),
        "rating": float(row.get("rating") or 0),
        "reviewCount": int(row.get("review_count") or 0),
        "soldCount": int(row.get("sold_count") or 0),
        "featured": bool(row.get("featured")),
        "active": bool(row.get("active")),
        "newArrival": bool(row.get("new_arrival")),
        "bestSeller": bool(row.get("best_seller")),
        "createdAt": row.get("created_at"),
        "updatedAt": row.get("updated_at"),
    }


class BookOdbcRepository:
    """Full CRUD repository for 'books' executed over ODBC (pyodbc)."""

    def list_books(
        self,
        page: int = 0,
        size: int = 12,
        sort: str = "bestseller",
        genre: Optional[str] = None,
        query: Optional[str] = None,
        min_price: Optional[float] = None,
        max_price: Optional[float] = None,
        min_rating: Optional[float] = None,
    ) -> Dict[str, Any]:
        where_clauses = ["active = 1"]
        params: List[Any] = []

        if genre:
            where_clauses.append("genre = ?")
            params.append(genre.strip())
        if query:
            pattern = f"%{query.strip().lower()}%"
            where_clauses.append(
                "(LOWER(title) LIKE ? OR LOWER(author) LIKE ? OR LOWER(genre) LIKE ? OR LOWER(COALESCE(isbn, '')) LIKE ?)"
            )
            params.extend([pattern, pattern, pattern, pattern])
        if min_price is not None:
            where_clauses.append("COALESCE(NULLIF(discounted_price, 0), price) >= ?")
            params.append(min_price)
        if max_price is not None:
            where_clauses.append("COALESCE(NULLIF(discounted_price, 0), price) <= ?")
            params.append(max_price)
        if min_rating is not None:
            where_clauses.append("rating >= ?")
            params.append(min_rating)

        where_sql = " AND ".join(where_clauses)
        order_sql = SORT_MAPPING.get(sort, "sold_count DESC")
        count_sql = f"SELECT COUNT(*) AS cnt FROM books WHERE {where_sql}"
        list_sql = f"SELECT * FROM books WHERE {where_sql} ORDER BY {order_sql} LIMIT ? OFFSET ?"

        start = time.perf_counter()
        with get_odbc_connection() as conn:
            cur = conn.cursor()
            cur.execute(count_sql, params)
            total = int(cur.fetchone()[0])

            cur.execute(list_sql, params + [int(size), int(page * size)])
            books = [_to_api_book(r) for r in rows_to_dicts(cur)]

        odbc_metrics.record_query("BookOdbcRepository.list_books", list_sql, (time.perf_counter() - start) * 1000)
        total_pages = (total + size - 1) // size if size > 0 else 1
        return {
            "books": books,
            "totalElements": total,
            "totalPages": total_pages,
            "currentPage": page,
            "source": "PYTHON_ODBC",
        }

    def get_by_id(self, book_id: int) -> Optional[Dict[str, Any]]:
        sql = "SELECT * FROM books WHERE id = ?"
        start = time.perf_counter()
        with get_odbc_connection() as conn:
            cur = conn.cursor()
            cur.execute(sql, (book_id,))
            rows = rows_to_dicts(cur)
        odbc_metrics.record_query("BookOdbcRepository.get_by_id", sql, (time.perf_counter() - start) * 1000)
        return _to_api_book(rows[0]) if rows else None

    def list_genres(self) -> List[str]:
        sql = "SELECT DISTINCT genre FROM books WHERE active = 1 AND genre IS NOT NULL ORDER BY genre ASC"
        start = time.perf_counter()
        with get_odbc_connection() as conn:
            cur = conn.cursor()
            cur.execute(sql)
            genres = [row[0] for row in cur.fetchall()]
        odbc_metrics.record_query("BookOdbcRepository.list_genres", sql, (time.perf_counter() - start) * 1000)
        return genres

    def create(self, payload: Dict[str, Any]) -> Dict[str, Any]:
        sql = """
            INSERT INTO books (
                title, author, isbn, price, discounted_price, stock_quantity,
                description, genre, language, pages, publisher, published_date,
                cover_image_url, featured, active, new_arrival, best_seller
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """
        params = (
            payload["title"].strip(),
            payload["author"].strip(),
            payload.get("isbn") or None,
            float(payload["price"]),
            float(payload["discountedPrice"]) if payload.get("discountedPrice") not in (None, "") else None,
            int(payload.get("stockQuantity", 0)),
            payload.get("description"),
            payload.get("genre"),
            payload.get("language", "English"),
            int(payload["pages"]) if payload.get("pages") not in (None, "") else None,
            payload.get("publisher"),
            payload.get("publishedDate") or None,
            payload.get("coverImageUrl"),
            1 if payload.get("featured") else 0,
            1 if payload.get("active", True) else 0,
            1 if payload.get("newArrival") else 0,
            1 if payload.get("bestSeller") else 0,
        )
        start = time.perf_counter()
        with get_odbc_connection(autocommit=False) as conn:
            cur = conn.cursor()
            cur.execute(sql, params)
            cur.execute("SELECT LAST_INSERT_ID()")
            new_id = int(cur.fetchone()[0])
            conn.commit()
        odbc_metrics.record_query("BookOdbcRepository.create", "INSERT INTO books ...", (time.perf_counter() - start) * 1000)
        created = self.get_by_id(new_id)
        if not created:
            raise RuntimeError("Failed to read back inserted book")
        return created

    def update(self, book_id: int, payload: Dict[str, Any]) -> Optional[Dict[str, Any]]:
        existing = self.get_by_id(book_id)
        if not existing:
            return None

        sql = """
            UPDATE books SET
                title = ?, author = ?, isbn = ?, price = ?, discounted_price = ?, stock_quantity = ?,
                description = ?, genre = ?, language = ?, pages = ?, publisher = ?, published_date = ?,
                cover_image_url = ?, featured = ?, active = ?, new_arrival = ?, best_seller = ?,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
        """
        params = (
            payload.get("title", existing["title"]),
            payload.get("author", existing["author"]),
            payload.get("isbn", existing["isbn"]) or None,
            float(payload.get("price", existing["price"])),
            float(payload["discountedPrice"]) if payload.get("discountedPrice") not in (None, "") else existing["discountedPrice"],
            int(payload.get("stockQuantity", existing["stockQuantity"])),
            payload.get("description", existing["description"]),
            payload.get("genre", existing["genre"]),
            payload.get("language", existing["language"] or "English"),
            int(payload["pages"]) if payload.get("pages") not in (None, "") else existing["pages"],
            payload.get("publisher", existing["publisher"]),
            payload.get("publishedDate", existing["publishedDate"]) or None,
            payload.get("coverImageUrl", existing["coverImageUrl"]),
            1 if payload.get("featured", existing["featured"]) else 0,
            1 if payload.get("active", existing["active"]) else 0,
            1 if payload.get("newArrival", existing["newArrival"]) else 0,
            1 if payload.get("bestSeller", existing["bestSeller"]) else 0,
            book_id,
        )
        start = time.perf_counter()
        with get_odbc_connection(autocommit=False) as conn:
            cur = conn.cursor()
            cur.execute(sql, params)
            conn.commit()
        odbc_metrics.record_query("BookOdbcRepository.update", "UPDATE books SET ... WHERE id = ?", (time.perf_counter() - start) * 1000)
        return self.get_by_id(book_id)

    def soft_delete(self, book_id: int) -> bool:
        sql = "UPDATE books SET active = 0, updated_at = CURRENT_TIMESTAMP WHERE id = ?"
        start = time.perf_counter()
        with get_odbc_connection(autocommit=False) as conn:
            cur = conn.cursor()
            cur.execute(sql, (book_id,))
            affected = cur.rowcount
            conn.commit()
        odbc_metrics.record_query("BookOdbcRepository.soft_delete", sql, (time.perf_counter() - start) * 1000)
        return affected > 0
