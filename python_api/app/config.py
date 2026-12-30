import os
from dataclasses import dataclass
from dotenv import load_dotenv

load_dotenv()


@dataclass(frozen=True)
class Settings:
    host: str = os.getenv("MYSQL_HOST", "localhost")
    port: int = int(os.getenv("MYSQL_PORT", "3306"))
    database: str = os.getenv("MYSQL_DATABASE", "bookstore_db")
    user: str = os.getenv("MYSQL_USER", "bookstore_user")
    password: str = os.getenv("MYSQL_PASSWORD", "bookstore_pass_123")
    odbc_dsn: str = os.getenv("ODBC_DSN", "").strip()
    odbc_driver: str = os.getenv("ODBC_DRIVER", "").strip()
    api_port: int = int(os.getenv("PYTHON_API_PORT", "5000"))
    secret_key: str = os.getenv("PYTHON_API_SECRET", "bookstore-dbms-python-odbc-secret-2026")


settings = Settings()
