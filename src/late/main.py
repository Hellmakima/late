from contextlib import asynccontextmanager
from fastapi import FastAPI
from late.routers import ui
app = FastAPI()

app.include_router(ui.router)