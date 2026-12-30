import csv
import io
from flask import Blueprint, Response, jsonify
from app.repositories.dbms_repository import DbmsOdbcRepository

analytics_bp = Blueprint("py_analytics", __name__, url_prefix="/api/py/analytics")
dbms_repo = DbmsOdbcRepository()


@analytics_bp.get("/dashboard")
def sales_dashboard():
    return jsonify(dbms_repo.call_sales_dashboard())


@analytics_bp.get("/genres")
def genre_analytics():
    return jsonify(dbms_repo.query_view("vw_genre_analytics"))


@analytics_bp.get("/low-stock")
def low_stock():
    return jsonify(dbms_repo.query_view("vw_low_stock_books"))


@analytics_bp.get("/audit-log")
def audit_log():
    return jsonify(dbms_repo.query_view("inventory_audit_log"))


@analytics_bp.get("/export/catalog.csv")
def export_catalog_csv():
    data = dbms_repo.query_view("vw_book_catalog_summary")
    buf = io.StringIO()
    cols = data.get("columns", [])
    writer = csv.DictWriter(buf, fieldnames=cols)
    writer.writeheader()
    for row in data.get("rows", []):
        writer.writerow(row)
    return Response(
        buf.getvalue(),
        mimetype="text/csv",
        headers={"Content-Disposition": "attachment; filename=bookstore_catalog_odbc_report.csv"},
    )
