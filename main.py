from datetime import datetime, timedelta

from models import EndCount, RepeatConfig, TaskTemplate, Week
from utils import generate_tasks

r = RepeatConfig(
    start=datetime.now() + timedelta(days=1),
    interval=1,
    frequency="month",
    weekdays=None,
    monthly_mode=Week.LASTWEEK,
    end=EndCount(type="count", value=30),
)

t = TaskTemplate(
    id=1, desc=None, name="Sample Task", is_active=True, repeat=r, generated_upto=None
)

tasks = generate_tasks(t=t)

[print(task.time) for task in tasks]
