from apscheduler.schedulers.asyncio import AsyncIOScheduler

from db import get_all_templates, insert_instances
from utils import generate_tasks


def sync_tasks():
    templates = get_all_templates()
    for template in templates:
        tasks = generate_tasks(template)
        if tasks:
            insert_instances(tasks)


scheduler = AsyncIOScheduler()
