from flask import Blueprint, g, jsonify, request
from app.auth_utils import require_auth
from app.repositories.cart_repository import CartOdbcRepository

cart_bp = Blueprint("py_cart", __name__, url_prefix="/api/py/cart")
repo = CartOdbcRepository()


@cart_bp.get("")
@require_auth()
def get_cart():
    return jsonify(repo.get_cart(g.current_user["id"]))


@cart_bp.post("/add")
@require_auth()
def add_to_cart():
    payload = request.get_json(force=True) or {}
    if payload.get("bookId") is None:
        return jsonify({"error": "bookId is required"}), 400
    try:
        cart = repo.add_item(
            g.current_user["id"],
            int(payload["bookId"]),
            int(payload.get("quantity", 1)),
        )
        return jsonify(cart)
    except ValueError as exc:
        return jsonify({"error": str(exc)}), 400


@cart_bp.put("/update")
@require_auth()
def update_cart():
    payload = request.get_json(force=True) or {}
    if payload.get("bookId") is None or payload.get("quantity") is None:
        return jsonify({"error": "bookId and quantity are required"}), 400
    cart = repo.update_item(
        g.current_user["id"],
        int(payload["bookId"]),
        int(payload["quantity"]),
    )
    return jsonify(cart)


@cart_bp.delete("/remove/<int:book_id>")
@require_auth()
def remove_from_cart(book_id: int):
    return jsonify(repo.remove_item(g.current_user["id"], book_id))
