from datetime import datetime, timedelta
import time
from typing import Any, Dict, List, Optional
import uuid
from app.odbc.connection import get_odbc_connection, rows_to_dicts
from app.odbc.metrics import odbc_metrics


class OrderOdbcRepository:
    """Orders CRUD + ACID Checkout Transaction over ODBC."""

    def place_order_acid(self, user_id: int, payment_method: str = "CASH_ON_DELIVERY", coupon_code: Optional[str] = None) -> Dict[str, Any]:
        start = time.perf_counter()
        with get_odbc_connection(autocommit=False) as conn:
            try:
                cur = conn.cursor()
                cur.execute("SELECT id FROM carts WHERE user_id = ?", (user_id,))
                cart_row = cur.fetchone()
                if not cart_row:
                    raise ValueError("Cart is empty")
                cart_id = int(cart_row[0])

                cur.execute("SELECT book_id, quantity FROM cart_items WHERE cart_id = ?", (cart_id,))
                cart_lines = cur.fetchall()
                if not cart_lines:
                    raise ValueError("Cart is empty")

                priced_lines = []
                subtotal = 0.0
                for book_id, qty in cart_lines:
                    cur.execute(
                        "SELECT title, price, discounted_price, stock_quantity FROM books WHERE id = ? AND active = 1 FOR UPDATE",
                        (book_id,),
                    )
                    b = cur.fetchone()
                    if not b:
                        raise ValueError(f"Book {book_id} not found")
                    title, price, disc, stock = b[0], float(b[1]), float(b[2]) if b[2] is not None else None, int(b[3])
                    if stock < int(qty):
                        raise ValueError(f"Insufficient stock for {title}. Available: {stock}")
                    eff = disc if (disc is not None and disc > 0) else price
                    line_total = round(eff * int(qty), 2)
                    subtotal += line_total
                    priced_lines.append((book_id, int(qty), price, disc, line_total))

                shipping = 0.0 if subtotal >= 499 else 49.0
                tax = round(subtotal * 0.05, 2)
                discount = 0.0
                applied_code = None

                if coupon_code and coupon_code.strip():
                    norm_code = coupon_code.strip().upper()
                    cur.execute("CALL sp_validate_coupon(?, ?, @v_valid, @v_disc, @v_msg)", (norm_code, subtotal))
                    cur.execute("SELECT @v_valid, @v_disc")
                    c_res = cur.fetchone()
                    if c_res and int(c_res[0] or 0) == 1:
                        discount = float(c_res[1] or 0)
                        applied_code = norm_code
                        cur.execute("UPDATE coupons SET used_count = used_count + 1 WHERE UPPER(code) = ?", (norm_code,))

                total = max(0.0, round(subtotal + shipping + tax - discount, 2))
                order_number = f"ORD-{int(time.time() * 1000)}-{uuid.uuid4().hex[:4].upper()}"
                payment_status = "PENDING" if payment_method == "CASH_ON_DELIVERY" else "PAID"
                tx_id = f"TXN-{uuid.uuid4().hex[:8].upper()}" if payment_status == "PAID" else None
                est_delivery = (datetime.now() + timedelta(days=5)).strftime("%Y-%m-%d %H:%M:%S")

                cur.execute(
                    """
                    INSERT INTO orders (
                        order_number, user_id, subtotal, shipping_charge, tax_amount, discount_amount,
                        total_amount, status, payment_method, payment_status, payment_transaction_id,
                        coupon_code, estimated_delivery
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, 'CONFIRMED', ?, ?, ?, ?, ?)
                    """,
                    (order_number, user_id, subtotal, shipping, tax, discount, total,
                     payment_method, payment_status, tx_id, applied_code, est_delivery),
                )
                cur.execute("SELECT LAST_INSERT_ID()")
                order_id = int(cur.fetchone()[0])

                for book_id, qty, price, disc, line_total in priced_lines:
                    cur.execute(
                        "INSERT INTO order_items (order_id, book_id, quantity, unit_price, discounted_price, total_price) VALUES (?, ?, ?, ?, ?, ?)",
                        (order_id, book_id, qty, price, disc, line_total),
                    )
                    cur.execute(
                        "UPDATE books SET stock_quantity = stock_quantity - ?, sold_count = sold_count + ? WHERE id = ?",
                        (qty, qty, book_id),
                    )

                cur.execute("DELETE FROM cart_items WHERE cart_id = ?", (cart_id,))
                conn.commit()
                odbc_metrics.record_commit("OrderOdbcRepository.place_order_acid", (time.perf_counter() - start) * 1000)

                return {
                    "orderId": order_id,
                    "orderNumber": order_number,
                    "subtotal": subtotal,
                    "shippingCharge": shipping,
                    "taxAmount": tax,
                    "discountAmount": discount,
                    "totalAmount": total,
                    "status": "CONFIRMED",
                    "paymentStatus": payment_status,
                    "transactionProtocol": "ODBC_ACID_MANUAL_COMMIT",
                }
            except Exception as exc:
                conn.rollback()
                odbc_metrics.record_rollback("OrderOdbcRepository.place_order_acid", str(exc))
                raise

    def list_orders(self, user_id: Optional[int] = None) -> List[Dict[str, Any]]:
        sql = "SELECT * FROM vw_order_details"
        params: List[Any] = []
        if user_id is not None:
            sql += " WHERE user_id = ?"
            params.append(user_id)
        sql += " ORDER BY ordered_at DESC"

        start = time.perf_counter()
        with get_odbc_connection() as conn:
            cur = conn.cursor()
            cur.execute(sql, params)
            rows = rows_to_dicts(cur)
        odbc_metrics.record_query("OrderOdbcRepository.list_orders", sql, (time.perf_counter() - start) * 1000)
        return rows

    def update_status(self, order_id: int, status: str) -> bool:
        allowed = {"PENDING", "CONFIRMED", "PROCESSING", "SHIPPED", "DELIVERED", "CANCELLED", "RETURNED"}
        if status not in allowed:
            raise ValueError(f"Invalid order status: {status}")
        sql = "UPDATE orders SET status = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?"
        start = time.perf_counter()
        with get_odbc_connection(autocommit=False) as conn:
            cur = conn.cursor()
            cur.execute(sql, (status, order_id))
            affected = cur.rowcount
            conn.commit()
        odbc_metrics.record_query("OrderOdbcRepository.update_status", sql, (time.perf_counter() - start) * 1000)
        return affected > 0
