from late.utils import load_tasks
from contextlib import asynccontextmanager
from fastapi import FastAPI
from late.routers import ui

app = FastAPI()
app.state.tasks = load_tasks()
app.include_router(ui.router)
