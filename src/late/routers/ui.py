from fastapi import APIRouter
from fastapi.templating import Jinja2Templates
from fastapi.responses import HTMLResponse
from fastapi.requests import Request
from fastapi.routing import APIRoute
from late.utils import load_tasks
templates = Jinja2Templates(directory="src/late/templates")
router = APIRouter()


@router.get("/")
def index(request: Request) -> HTMLResponse:
    tasks = load_tasks()
    return templates.TemplateResponse(
        request=request,
        name="index.html",
        context={
            "tasks": tasks
        },
    )


# @router.get("/{path:path}")
# def index(path: str) -> HTMLResponse:
#     return templates.TemplateResponse(
#         "index.html",
#         {
#             "request": request,
#             "url_for": url_for,
#         },
#     )