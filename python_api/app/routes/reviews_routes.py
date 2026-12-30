from flask import Blueprint, g, jsonify, request
from app.auth_utils import require_auth
from app.repositories.review_repository import ReviewOdbcRepository

reviews_bp = Blueprint("py_reviews", __name__, url_prefix="/api/py/books/<int:book_id>/reviews")
repo = ReviewOdbcRepository()


@reviews_bp.get("")
def list_reviews(book_id: int):
    reviews = repo.list_for_book(book_id)
    return jsonify({"reviews": reviews, "count": len(reviews), "source": "PYTHON_ODBC"})


@reviews_bp.post("")
@require_auth()
def create_review(book_id: int):
    payload = request.get_json(force=True) or {}
    try:
        created = repo.create(
            user_id=g.current_user["id"],
            book_id=book_id,
            rating=int(payload.get("rating", 5)),
            title=payload.get("title", "Great Read"),
            comment=payload.get("comment", ""),
        )
        return jsonify(created), 201
    except Exception as exc:
        return jsonify({"error": str(exc)}), 400
