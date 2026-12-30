from flask import Blueprint, jsonify, request
from app.auth_utils import require_auth
from app.odbc.connection import get_odbc_diagnostics
from app.repositories.dbms_repository import DbmsOdbcRepository

dbms_bp = Blueprint("py_dbms", __name__, url_prefix="/api/py/dbms")
repo = DbmsOdbcRepository()


@dbms_bp.get("/status")
def odbc_status():
    return jsonify(get_odbc_diagnostics())


@dbms_bp.get("/schema")
def odbc_schema():
    return jsonify(repo.get_schema_metadata())


@dbms_bp.get("/views/<string:view_name>")
def query_view(view_name: str):
    try:
        return jsonify(repo.query_view(view_name))
    except ValueError as exc:
        return jsonify({"error": str(exc)}), 400


@dbms_bp.get("/dashboard")
def call_dashboard():
    return jsonify(repo.call_sales_dashboard())


@dbms_bp.post("/coupons/validate")
def validate_coupon():
    payload = request.get_json(force=True) or {}
    code = str(payload.get("code", "")).strip()
    subtotal = float(payload.get("subtotal", 0))
    return jsonify(repo.validate_coupon(code, subtotal))


@dbms_bp.post("/restock")
@require_auth(admin_only=True)
def restock():
    payload = request.get_json(force=True) or {}
    if payload.get("bookId") is None or payload.get("quantity") is None:
        return jsonify({"error": "bookId and quantity are required"}), 400
    return jsonify(repo.call_restock_book(int(payload["bookId"]), int(payload["quantity"])))


@dbms_bp.post("/reorder-alerts")
def generate_reorder_alerts():
    return jsonify(repo.call_generate_reorder_alerts())


@dbms_bp.post("/query")
def readonly_sql_explorer():
    payload = request.get_json(force=True) or {}
    sql_text = str(payload.get("sql", ""))
    try:
        return jsonify(repo.run_safe_readonly_sql(sql_text))
    except ValueError as exc:
        return jsonify({"error": str(exc)}), 400


@dbms_bp.post("/explain")
def explain_sql():
    payload = request.get_json(force=True) or {}
    sql_text = str(payload.get("sql", ""))
    try:
        return jsonify(repo.explain_readonly_sql(sql_text))
    except ValueError as exc:
        return jsonify({"error": str(exc)}), 400
