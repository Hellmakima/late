import uvicorn
from late.main import app


def main():
    uvicorn.run(app, host="0.0.0.0", port=8000)
