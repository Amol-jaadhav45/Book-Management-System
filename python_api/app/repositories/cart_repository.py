import time
from typing import Any, Dict, List
from app.odbc.connection import get_odbc_connection, rows_to_dicts
from app.odbc.metrics import odbc_metrics


class CartOdbcRepository:
    """Cart CRUD repository via ODBC."""

    def _get_or_create_cart_id(self, cur, user_id: int) -> int:
        cur.execute("SELECT id FROM carts WHERE user_id = ?", (user_id,))
        row = cur.fetchone()
        if row:
            return int(row[0])
        cur.execute("INSERT INTO carts (user_id) VALUES (?)", (user_id,))
        cur.execute("SELECT LAST_INSERT_ID()")
        return int(cur.fetchone()[0])

    def get_cart(self, user_id: int) -> Dict[str, Any]:
        sql = """
            SELECT ci.id AS item_id, ci.quantity, b.id AS book_id, b.title, b.author, b.genre,
                   b.price, b.discounted_price, b.cover_image_url, b.stock_quantity
            FROM carts c
            JOIN cart_items ci ON ci.cart_id = c.id
            JOIN books b ON b.id = ci.book_id
            WHERE c.user_id = ?
        """
        start = time.perf_counter()
        with get_odbc_connection() as conn:
            cur = conn.cursor()
            cur.execute(sql, (user_id,))
            rows = rows_to_dicts(cur)
        odbc_metrics.record_query("CartOdbcRepository.get_cart", sql, (time.perf_counter() - start) * 1000)

        items: List[Dict[str, Any]] = []
        total_items = 0
        total_price = 0.0
        for r in rows:
            price = float(r["price"])
            disc = float(r["discounted_price"]) if r.get("discounted_price") is not None else None
            eff = disc if (disc is not None and disc > 0) else price
            qty = int(r["quantity"])
            total_items += qty
            total_price += eff * qty
            items.append({
                "id": r["item_id"],
                "quantity": qty,
                "totalPrice": round(eff * qty, 2),
                "book": {
                    "id": r["book_id"],
                    "title": r["title"],
                    "author": r["author"],
                    "genre": r["genre"],
                    "price": price,
                    "discountedPrice": disc,
                    "coverImageUrl": r["cover_image_url"],
                    "stockQuantity": int(r["stock_quantity"]),
                },
            })
        return {"items": items, "totalItems": total_items, "totalPrice": round(total_price, 2), "source": "PYTHON_ODBC"}

    def add_item(self, user_id: int, book_id: int, quantity: int = 1) -> Dict[str, Any]:
        if quantity <= 0:
            raise ValueError("Quantity must be positive")
        start = time.perf_counter()
        with get_odbc_connection(autocommit=False) as conn:
            cur = conn.cursor()
            cur.execute("SELECT stock_quantity, active FROM books WHERE id = ?", (book_id,))
            book_row = cur.fetchone()
            if not book_row or not book_row[1]:
                raise ValueError("Book not found or inactive")
            stock = int(book_row[0])
            if stock <= 0:
                raise ValueError("Book is out of stock")

            cart_id = self._get_or_create_cart_id(cur, user_id)
            cur.execute("SELECT id, quantity FROM cart_items WHERE cart_id = ? AND book_id = ?", (cart_id, book_id))
            existing = cur.fetchone()
            if existing:
                new_qty = int(existing[1]) + quantity
                if new_qty > stock:
                    raise ValueError(f"Only {stock} copies available in stock")
                cur.execute("UPDATE cart_items SET quantity = ? WHERE id = ?", (new_qty, existing[0]))
            else:
                if quantity > stock:
                    raise ValueError(f"Only {stock} copies available in stock")
                cur.execute("INSERT INTO cart_items (cart_id, book_id, quantity) VALUES (?, ?, ?)", (cart_id, book_id, quantity))
            conn.commit()
        odbc_metrics.record_query("CartOdbcRepository.add_item", "INSERT/UPDATE cart_items", (time.perf_counter() - start) * 1000)
        return self.get_cart(user_id)

    def update_item(self, user_id: int, book_id: int, quantity: int) -> Dict[str, Any]:
        if quantity <= 0:
            return self.remove_item(user_id, book_id)
        start = time.perf_counter()
        with get_odbc_connection(autocommit=False) as conn:
            cur = conn.cursor()
            cart_id = self._get_or_create_cart_id(cur, user_id)
            cur.execute("UPDATE cart_items SET quantity = ? WHERE cart_id = ? AND book_id = ?", (quantity, cart_id, book_id))
            conn.commit()
        odbc_metrics.record_query("CartOdbcRepository.update_item", "UPDATE cart_items", (time.perf_counter() - start) * 1000)
        return self.get_cart(user_id)

    def remove_item(self, user_id: int, book_id: int) -> Dict[str, Any]:
        start = time.perf_counter()
        with get_odbc_connection(autocommit=False) as conn:
            cur = conn.cursor()
            cur.execute(
                "DELETE ci FROM cart_items ci JOIN carts c ON c.id = ci.cart_id WHERE c.user_id = ? AND ci.book_id = ?",
                (user_id, book_id),
            )
            conn.commit()
        odbc_metrics.record_query("CartOdbcRepository.remove_item", "DELETE FROM cart_items", (time.perf_counter() - start) * 1000)
        return self.get_cart(user_id)
