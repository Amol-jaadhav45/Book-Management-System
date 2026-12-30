from functools import wraps
from typing import Any, Callable, Dict, Optional
from flask import g, jsonify, request
from itsdangerous import BadSignature, SignatureExpired, URLSafeTimedSerializer
from app.config import settings

_serializer = URLSafeTimedSerializer(settings.secret_key, salt="bookstore-py-auth")


def create_auth_token(user: Dict[str, Any]) -> str:
    return _serializer.dumps({
        "id": user["id"],
        "email": user["email"],
        "role": user.get("role", "ROLE_USER"),
        "name": user.get("name", ""),
    })


def decode_auth_token(token: str, max_age_seconds: int = 86400) -> Optional[Dict[str, Any]]:
    try:
        return _serializer.loads(token, max_age=max_age_seconds)
    except (BadSignature, SignatureExpired):
        return None


def require_auth(admin_only: bool = False) -> Callable:
    def decorator(fn: Callable) -> Callable:
        @wraps(fn)
        def wrapper(*args, **kwargs):
            auth_header = request.headers.get("Authorization", "")
            if not auth_header.startswith("Bearer "):
                return jsonify({"error": "Missing or invalid Authorization Bearer token"}), 401
            token = auth_header.removeprefix("Bearer ").strip()
            claims = decode_auth_token(token)
            if not claims:
                return jsonify({"error": "Invalid or expired token"}), 401
            if admin_only and claims.get("role") != "ROLE_ADMIN":
                return jsonify({"error": "Admin role required"}), 403
            g.current_user = claims
            return fn(*args, **kwargs)
        return wrapper
    return decorator
