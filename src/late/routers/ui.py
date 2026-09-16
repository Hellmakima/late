from late.models import Task
from fastapi import APIRouter
from fastapi.templating import Jinja2Templates
from fastapi.responses import HTMLResponse
from fastapi.requests import Request
from fastapi.routing import APIRoute
from datetime import datetime

templates = Jinja2Templates(directory="src/late/templates")
router = APIRouter()


@router.get("/")
def index(request: Request) -> HTMLResponse:
    now = datetime.now()
    tasks: list[Task] = request.app.state.tasks
    tasks = [
        task for task in tasks if task.next_occurrence and task.next_occurrence < now
    ]
    return templates.TemplateResponse(
        request=request,
        name="index.html",
        context={"tasks": tasks},
    )


@router.get("/{task_id:int}/reschedule")
def reschedule(task_id: int, request: Request, time: datetime) -> HTMLResponse:
    task = request.app.state.tasks[task_id]
    task.next_occurrence = time
    request.app.state.tasks[task_id] = task
    return templates.TemplateResponse(
        request=request,
        name="index.html",
        context={"tasks": request.app.state.tasks},
    )
