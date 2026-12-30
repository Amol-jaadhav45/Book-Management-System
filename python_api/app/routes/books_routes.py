from flask import Blueprint, jsonify, request
from app.auth_utils import require_auth
from app.repositories.book_repository import BookOdbcRepository

books_bp = Blueprint("py_books", __name__, url_prefix="/api/py/books")
repo = BookOdbcRepository()


@books_bp.get("")
def list_books():
    page = int(request.args.get("page", 0))
    size = int(request.args.get("size", 12))
    sort = request.args.get("sort", "bestseller")
    genre = request.args.get("genre") or None
    q = request.args.get("q") or None
    min_price = float(request.args["minPrice"]) if request.args.get("minPrice") else None
    max_price = float(request.args["maxPrice"]) if request.args.get("maxPrice") else None
    min_rating = float(request.args["minRating"]) if request.args.get("minRating") else None

    result = repo.list_books(
        page=page,
        size=size,
        sort=sort,
        genre=genre,
        query=q,
        min_price=min_price,
        max_price=max_price,
        min_rating=min_rating,
    )
    return jsonify(result)


@books_bp.get("/genres")
def get_genres():
    return jsonify(repo.list_genres())


@books_bp.get("/<int:book_id>")
def get_book(book_id: int):
    book = repo.get_by_id(book_id)
    if not book:
        return jsonify({"error": "Book not found"}), 404
    return jsonify(book)


@books_bp.post("")
@require_auth(admin_only=True)
def create_book():
    payload = request.get_json(force=True) or {}
    if not payload.get("title") or not payload.get("author") or payload.get("price") is None:
        return jsonify({"error": "title, author, and price are required"}), 400
    created = repo.create(payload)
    return jsonify(created), 201


@books_bp.put("/<int:book_id>")
@require_auth(admin_only=True)
def update_book(book_id: int):
    payload = request.get_json(force=True) or {}
    updated = repo.update(book_id, payload)
    if not updated:
        return jsonify({"error": "Book not found"}), 404
    return jsonify(updated)


@books_bp.delete("/<int:book_id>")
@require_auth(admin_only=True)
def delete_book(book_id: int):
    ok = repo.soft_delete(book_id)
    if not ok:
        return jsonify({"error": "Book not found"}), 404
    return jsonify({"message": "Book soft-deleted via Python ODBC"})
