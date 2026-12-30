from flask import Flask, jsonify
from flask_cors import CORS

from app.odbc.connection import OdbcDriverNotFoundError, get_odbc_diagnostics
from app.routes.analytics_routes import analytics_bp
from app.routes.auth_routes import auth_bp
from app.routes.books_routes import books_bp
from app.routes.cart_routes import cart_bp
from app.routes.dbms_routes import dbms_bp
from app.routes.orders_routes import orders_bp
from app.routes.reviews_routes import reviews_bp


def create_app() -> Flask:
    app = Flask(__name__)
    CORS(app, resources={r"/api/*": {"origins": "*"}}, supports_credentials=True)

    app.register_blueprint(books_bp)
    app.register_blueprint(auth_bp)
    app.register_blueprint(cart_bp)
    app.register_blueprint(orders_bp)
    app.register_blueprint(reviews_bp)
    app.register_blueprint(analytics_bp)
    app.register_blueprint(dbms_bp)

    @app.get("/api/py/health")
    def health():
        diag = get_odbc_diagnostics()
        code = 200 if diag.get("connected") else 503
        return jsonify(diag), code

    @app.errorhandler(OdbcDriverNotFoundError)
    def handle_missing_odbc_driver(err):
        return jsonify({"error": str(err), "code": "ODBC_DRIVER_MISSING"}), 503

    @app.errorhandler(Exception)
    def handle_unexpected_error(err):
        return jsonify({"error": str(err)}), 500

    return app
