from contextlib import contextmanager
from datetime import date, datetime
from decimal import Decimal
import time
from typing import Any, Dict, Generator, List, Optional
import pyodbc

from app.config import settings
from app.odbc.metrics import odbc_metrics


class OdbcDriverNotFoundError(RuntimeError):
    """Raised when no MySQL/MariaDB ODBC driver is installed on the host."""


def find_mysql_odbc_driver() -> Optional[str]:
    if settings.odbc_driver:
        return settings.odbc_driver

    installed = pyodbc.drivers()
    # Prefer Unicode MySQL Connector/ODBC drivers first (9.x, 8.x, etc.)
    preferred_keywords = ("mysql odbc", "mariadb odbc")
    unicode_matches = [
        d for d in installed
        if any(k in d.lower() for k in preferred_keywords) and "unicode" in d.lower()
    ]
    if unicode_matches:
        return sorted(unicode_matches, reverse=True)[0]

    any_matches = [
        d for d in installed
        if any(k in d.lower() for k in preferred_keywords)
    ]
    if any_matches:
        return sorted(any_matches, reverse=True)[0]

    return None


def build_odbc_connection_string() -> str:
    if settings.odbc_dsn:
        return (
            f"DSN={settings.odbc_dsn};"
            f"UID={settings.user};"
            f"PWD={settings.password};"
            f"DATABASE={settings.database};"
        )

    driver = find_mysql_odbc_driver()
    if not driver:
        raise OdbcDriverNotFoundError(
            "MySQL Connector/ODBC driver is not installed. "
            "Install 'Oracle.MySQLConnectorODBC' (e.g. winget install Oracle.MySQLConnectorODBC) "
            f"or configure ODBC_DSN. Detected ODBC drivers: {pyodbc.drivers()}"
        )

    return (
        f"DRIVER={{{driver}}};"
        f"SERVER={settings.host};"
        f"PORT={settings.port};"
        f"DATABASE={settings.database};"
        f"UID={settings.user};"
        f"PWD={settings.password};"
        "CHARSET=utf8mb4;"
    )


@contextmanager
def get_odbc_connection(autocommit: bool = True) -> Generator[pyodbc.Connection, None, None]:
    conn_str = build_odbc_connection_string()
    conn = pyodbc.connect(conn_str, autocommit=autocommit, timeout=10)
    try:
        yield conn
    finally:
        conn.close()


def serialize_value(val: Any) -> Any:
    if isinstance(val, Decimal):
        return float(val)
    if isinstance(val, (datetime, date)):
        return val.isoformat()
    if isinstance(val, bytes):
        return val.decode("utf-8", errors="replace")
    return val


def rows_to_dicts(cursor: pyodbc.Cursor) -> List[Dict[str, Any]]:
    if not cursor.description:
        return []
    columns = [col[0] for col in cursor.description]
    return [
        {columns[i]: serialize_value(row[i]) for i in range(len(columns))}
        for row in cursor.fetchall()
    ]


def get_odbc_diagnostics() -> Dict[str, Any]:
    installed_drivers = pyodbc.drivers()
    selected_driver = find_mysql_odbc_driver()

    status: Dict[str, Any] = {
        "protocol": "ODBC (Open Database Connectivity via pyodbc)",
        "pyodbcVersion": pyodbc.version,
        "installedDrivers": installed_drivers,
        "selectedDriver": selected_driver,
        "dsnConfigured": settings.odbc_dsn or None,
        "targetHost": f"{settings.host}:{settings.port}",
        "targetDatabase": settings.database,
    }

    start = time.perf_counter()
    try:
        with get_odbc_connection(autocommit=True) as conn:
            cursor = conn.cursor()
            cursor.execute("SELECT VERSION() AS mysql_version, DATABASE() AS active_db, CURRENT_USER() AS db_user")
            info = rows_to_dicts(cursor)[0]
            ping_ms = round((time.perf_counter() - start) * 1000, 2)
            odbc_metrics.record_query("ODBC_HEALTH_CHECK", "SELECT VERSION(), DATABASE()", ping_ms)

            status["connected"] = True
            status["pingMs"] = ping_ms
            status["driverName"] = conn.getinfo(pyodbc.SQL_DRIVER_NAME)
            status["driverVersion"] = conn.getinfo(pyodbc.SQL_DRIVER_VER)
            status["odbcVersion"] = conn.getinfo(pyodbc.SQL_ODBC_VER)
            status["dbmsName"] = conn.getinfo(pyodbc.SQL_DBMS_NAME)
            status["dbmsVersion"] = info.get("mysql_version")
            status["activeDatabase"] = info.get("active_db")
            status["dbUser"] = info.get("db_user")
    except Exception as exc:
        status["connected"] = False
        status["error"] = str(exc)

    status["metrics"] = odbc_metrics.snapshot()
    return status
