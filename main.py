from datetime import datetime
from models import TaskTemplate, RepeatConfig
from utils import generate_tasks
from db import Session, engine

r = RepeatConfig(
    start=datetime(2026, 7, 1, 10),
    interval=1,
    frequency="week",
    weekdays=[1,3],
    monthly_mode=None,
    end=None
)

task = TaskTemplate(
    id=3,
    name="Gym2",
    is_active=True,
    repeat=r
)

t = generate_tasks(task)
with Session(engine) as session:
    # session.add(task)
    session.add_all(t)
    session.commit()
