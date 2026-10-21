from late.models import Task
from fastapi import APIRouter, Form
from fastapi.templating import Jinja2Templates
from fastapi.responses import HTMLResponse
from fastapi.requests import Request
from fastapi.routing import APIRoute
from datetime import datetime
from late.utils import save_tasks
from late.task_scheduler import scheduler
from functools import partial


templates = Jinja2Templates(directory="src/late/templates")
router = APIRouter()


def format_tasks(app) -> list[Task]:
    now = datetime.now()
    tasks: dict[int, Task] = app.state.tasks

    a = [
        task for task in tasks.values() if task.next_occurrence < now and task.is_active
    ]
    a.sort(key=lambda a: a.next_occurrence)
    return a


@router.get("/")
async def index(request: Request) -> HTMLResponse:
    now = datetime.now()
    tasks: list[Task] = format_tasks(request.app)
    return templates.TemplateResponse(
        request=request,
        name="index.html",
        context={"tasks": tasks, "now": now},
    )


@router.post("/{task_id:int}/done")
async def done(task_id: int, request: Request) -> HTMLResponse:
    now = datetime.now()
    tasks: dict[int, Task] = request.app.state.tasks
    task = tasks.get(task_id, None)
    if not task:
        tasks_list = format_tasks(request.app)
        response = templates.TemplateResponse(
            request=request,
            name="tasks_table.html",
            context={"tasks": tasks_list},
        )
        response.headers["HX-Trigger"] = (
            '{"showToast": {"message": "Failed!! Please try again", "type": "error"}}'
        )
        return response

    # print(f"found task {task_id} {task.model_dump_json(indent=2)}")
    task.mark_done()
    await scheduler.trigger("file_writer", partial(save_tasks, tasks))
    tasks_list = format_tasks(request.app)

    return templates.TemplateResponse(
        request=request,
        name="tasks_table.html",
        context={"tasks": tasks_list, "now": now},
    )


@router.post("/{task_id:int}/discard")
async def discard(task_id: int, request: Request) -> HTMLResponse:
    now = datetime.now()
    tasks: dict[int, Task] = request.app.state.tasks
    task = tasks.get(task_id, None)
    if not task:
        tasks_list = format_tasks(request.app)
        response = templates.TemplateResponse(
            request=request,
            name="tasks_table.html",
            context={"tasks": tasks_list},
        )
        response.headers["HX-Trigger"] = (
            '{"showToast": {"message": "Failed!! Please try again", "type": "error"}}'
        )
        return response
    task.advance_schedule()
    await scheduler.trigger("file_writer", partial(save_tasks, tasks))
    tasks_list = format_tasks(request.app)
    return templates.TemplateResponse(
        request=request,
        name="tasks_table.html",
        context={"tasks": tasks_list},
    )
