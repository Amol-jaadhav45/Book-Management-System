from flask import Blueprint, g, jsonify, request
from app.auth_utils import require_auth
from app.repositories.order_repository import OrderOdbcRepository

orders_bp = Blueprint("py_orders", __name__, url_prefix="/api/py/orders")
repo = OrderOdbcRepository()


@orders_bp.get("/my-orders")
@require_auth()
def my_orders():
    orders = repo.list_orders(user_id=g.current_user["id"])
    return jsonify({"orders": orders, "count": len(orders), "source": "PYTHON_ODBC"})


@orders_bp.get("")
@require_auth(admin_only=True)
def all_orders():
    orders = repo.list_orders()
    return jsonify({"orders": orders, "count": len(orders), "source": "PYTHON_ODBC"})


@orders_bp.post("/place")
@require_auth()
def place_order():
    payload = request.get_json(force=True) or {}
    try:
        placed = repo.place_order_acid(
            user_id=g.current_user["id"],
            payment_method=payload.get("paymentMethod", "CASH_ON_DELIVERY"),
            coupon_code=payload.get("couponCode"),
        )
        return jsonify(placed), 201
    except ValueError as exc:
        return jsonify({"error": str(exc)}), 400


@orders_bp.put("/<int:order_id>/status")
@require_auth(admin_only=True)
def update_status(order_id: int):
    payload = request.get_json(force=True) or {}
    status = payload.get("status", "")
    try:
        ok = repo.update_status(order_id, status)
        if not ok:
            return jsonify({"error": "Order not found"}), 404
        return jsonify({"message": "Order status updated via ODBC", "status": status})
    except ValueError as exc:
        return jsonify({"error": str(exc)}), 400
