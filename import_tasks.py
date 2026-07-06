# import tasks from google takeout
import json
from datetime import datetime

from sqlmodel import Session

from db import engine
from models import EndTime, RepeatConfig, TaskTemplate
from utils import generate_tasks

DAY_MAP = {
    "SUNDAY": 6,
    "MONDAY": 0,
    "TUESDAY": 1,
    "WEDNESDAY": 2,
    "THURSDAY": 3,
    "FRIDAY": 4,
    "SATURDAY": 5,
}


def parse_dt(s: str) -> datetime:
    return datetime.fromisoformat(s.replace("Z", "+00:00")).replace(tzinfo=None)


with open("Tasks.json") as f:
    data = json.load(f)

for recurrence in data["recurrences"]:
    schedule = recurrence["schedule"]
    title = recurrence["title"]
    start = parse_dt(schedule["first_instance_date"])
    interval_data = schedule["interval"]

    if "daily" in interval_data:
        frequency = "day"
        interval = interval_data["interval_multiplier"]
        weekdays = None
        monthly_mode = None
    elif "weekly" in interval_data:
        frequency = "week"
        interval = interval_data["interval_multiplier"]
        weekdays = [DAY_MAP[d] for d in interval_data["weekly"]["day_of_week"]]
        monthly_mode = None

    end = None
    if "end_condition" in schedule:
        end = EndTime(
            type="time", value=parse_dt(schedule["end_condition"]["date_boundary"])
        )

    repeat = RepeatConfig.model_construct(
        start=start,
        interval=interval,
        frequency=frequency,
        weekdays=weekdays,
        monthly_mode=monthly_mode,
        end=end,
    )

    template = TaskTemplate(name=title, is_active=True, repeat=repeat)

    with Session(engine) as session:
        session.add(template)
        session.flush()
        instances = generate_tasks(template)
        for inst in instances:
            session.add(inst)
        session.commit()

    print(f"Created: {title}")
