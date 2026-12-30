import os
import sys
from unittest.mock import MagicMock, patch

sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..")))

from app import create_app
from app.auth_utils import create_auth_token, decode_auth_token
from app.repositories.dbms_repository import DbmsOdbcRepository


def test_auth_token_roundtrip():
    token = create_auth_token({"id": 1, "email": "admin@bookstore.com", "role": "ROLE_ADMIN", "name": "Admin"})
    claims = decode_auth_token(token)
    assert claims is not None
    assert claims["id"] == 1
    assert claims["role"] == "ROLE_ADMIN"


def test_readonly_sql_explorer_blocks_mutations():
    repo = DbmsOdbcRepository()
    for bad_sql in [
        "DELETE FROM books",
        "DROP TABLE users",
        "UPDATE books SET price = 1",
        "SELECT * FROM books; DROP TABLE books",
        "INSERT INTO users VALUES (1)",
    ]:
        try:
            repo.run_safe_readonly_sql(bad_sql)
            assert False, f"Expected ValueError for: {bad_sql}"
        except ValueError:
            pass
        try:
            repo.explain_readonly_sql(bad_sql)
            assert False, f"Expected ValueError for EXPLAIN: {bad_sql}"
        except ValueError:
            pass


def test_view_whitelist_blocks_arbitrary_tables():
    repo = DbmsOdbcRepository()
    assert "vw_book_sales_ranking" in repo.query_view.__globals__["ALLOWED_VIEWS"]
    assert "vw_customer_spending_analytics" in repo.query_view.__globals__["ALLOWED_VIEWS"]
    try:
        repo.query_view("users")
        assert False, "Expected ValueError for non-whitelisted view"
    except ValueError:
        pass


def test_flask_books_and_security_routes():
    app = create_app()
    client = app.test_client()

    sample_books = {
        "books": [{"id": 1, "title": "The Alchemist", "author": "Paulo Coelho", "price": 599.0}],
        "totalElements": 1,
        "totalPages": 1,
        "currentPage": 0,
        "source": "PYTHON_ODBC",
    }

    with patch("app.routes.books_routes.repo.list_books", return_value=sample_books):
        resp = client.get("/api/py/books")
        assert resp.status_code == 200
        data = resp.get_json()
        assert data["source"] == "PYTHON_ODBC"
        assert data["books"][0]["title"] == "The Alchemist"

    # Protected admin POST without Bearer token must return 401
    resp_unauth = client.post("/api/py/books", json={"title": "Test", "author": "A", "price": 100})
    assert resp_unauth.status_code == 401

    # Protected user POST with ROLE_USER token must return 403
    user_token = create_auth_token({"id": 2, "email": "rahul@gmail.com", "role": "ROLE_USER", "name": "Rahul"})
    resp_forbidden = client.post(
        "/api/py/books",
        json={"title": "Test", "author": "A", "price": 100},
        headers={"Authorization": f"Bearer {user_token}"},
    )
    assert resp_forbidden.status_code == 403
