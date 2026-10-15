from late.utils import load_tasks, save_tasks
from contextlib import asynccontextmanager
from fastapi import FastAPI
from late.routers import ui
from late.task_scheduler import scheduler
from functools import partial


@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.tasks = load_tasks()
    yield
    await scheduler.trigger("file_writer", partial(save_tasks, app.state.tasks))
    await scheduler.flush()


app = FastAPI(lifespan=lifespan)

app.include_router(ui.router)
