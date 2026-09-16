from late.models import Task
from fastapi import APIRouter, Form
from fastapi.templating import Jinja2Templates
from fastapi.responses import HTMLResponse
from fastapi.requests import Request
from fastapi.routing import APIRoute
from datetime import datetime
from late.utils import save_tasks

templates = Jinja2Templates(directory="src/late/templates")
router = APIRouter()


@router.get("/")
async def index(request: Request) -> HTMLResponse:
    now = datetime.now()
    tasks: list[Task] = request.app.state.tasks.values()
    tasks = [task for task in tasks if task.next_occurrence < now and task.is_active]
    return templates.TemplateResponse(
        request=request,
        name="index.html",
        context={"tasks": tasks},
    )


@router.post("/{task_id:int}/reschedule")
async def reschedule(
    task_id: int, request: Request, time: datetime = Form(...)
) -> HTMLResponse:
    now = datetime.now()
    print(f"req {request}")
    tasks: dict[int, Task] = request.app.state.tasks
    task = tasks[task_id]
    task.next_occurrence = time
    save_tasks(tasks)
    tasks_list = [task for task in tasks.values() if task.next_occurrence < now and task.is_active]
    return templates.TemplateResponse(
        request=request,
        name="tasks_table.html",
        context={"tasks": tasks_list},
    )


@router.post("/{task_id:int}/done")
async def done(task_id: int, request: Request) -> HTMLResponse:
    now = datetime.now()
    tasks: dict[int, Task] = request.app.state.tasks
    task = tasks[task_id]
    # print(f"found task {task_id} {task.model_dump_json(indent=2)}")
    task.mark_done()
    save_tasks(tasks)
    tasks_list = [task for task in tasks.values() if task.next_occurrence < now and task.is_active]
    return templates.TemplateResponse(
        request=request,
        name="tasks_table.html",
        context={"tasks": tasks_list},
    )


@router.post("/{task_id}/reschedule-form")
async def reschedule_form(task_id: int, request: Request) -> HTMLResponse:
    task = request.app.state.tasks[task_id]
    return templates.TemplateResponse(
        request=request,
        name="time_picker.html",
        context={
            "request": request,
            "task": task,
            "now": datetime.now(),
        },
    )


@router.post("/{task_id:int}/discard")
async def discard(task_id: int, request: Request) -> HTMLResponse:
    now = datetime.now()
    tasks: dict[int, Task] = request.app.state.tasks
    task = tasks[task_id]
    task.next_occurrence = task.expiry
    task.expiry = task.generate_next_time(task.expiry)
    save_tasks(tasks)
    tasks_list = [task for task in tasks.values() if task.next_occurrence < now and task.is_active]
    return templates.TemplateResponse(
        request=request,
        name="tasks_table.html",
        context={"tasks": tasks_list},
    )
