import os
import sys

# Ensure python_api/ is on sys.path when invoked from project root
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from app import create_app
from app.config import settings

app = create_app()

if __name__ == "__main__":
    print("========================================")
    print(" BookStore Python ODBC API Starting!")
    print(f" Visit: http://localhost:{settings.api_port}/api/py/health")
    print("========================================")
    app.run(host="0.0.0.0", port=settings.api_port, debug=False)
