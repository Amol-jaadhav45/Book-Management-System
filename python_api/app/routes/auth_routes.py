from flask import Blueprint, g, jsonify, request
from app.auth_utils import create_auth_token, require_auth
from app.repositories.user_repository import UserOdbcRepository

auth_bp = Blueprint("py_auth", __name__, url_prefix="/api/py/auth")
repo = UserOdbcRepository()


@auth_bp.post("/register")
def register():
    payload = request.get_json(force=True) or {}
    for field in ("firstName", "lastName", "email", "password"):
        if not payload.get(field):
            return jsonify({"error": f"{field} is required"}), 400
    try:
        user = repo.register(
            first_name=payload["firstName"],
            last_name=payload["lastName"],
            email=payload["email"],
            password=payload["password"],
            phone=payload.get("phone", ""),
        )
        token = create_auth_token(user)
        return jsonify({"message": "Registered via Python ODBC", "user": user, "token": token}), 201
    except ValueError as exc:
        return jsonify({"error": str(exc)}), 409


@auth_bp.post("/login")
def login():
    payload = request.get_json(force=True) or {}
    email = payload.get("email", "")
    password = payload.get("password", "")
    if not email or not password:
        return jsonify({"error": "email and password are required"}), 400
    user = repo.authenticate(email, password)
    if not user:
        return jsonify({"error": "Invalid email or password"}), 401
    token = create_auth_token(user)
    return jsonify({"user": user, "token": token, "source": "PYTHON_ODBC"})


@auth_bp.get("/me")
@require_auth()
def me():
    user = repo.find_by_id(g.current_user["id"])
    if not user:
        return jsonify({"error": "User not found"}), 404
    return jsonify(user)


@auth_bp.get("/users")
@require_auth(admin_only=True)
def list_users():
    return jsonify({"users": repo.list_users(), "source": "PYTHON_ODBC"})
