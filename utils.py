import calendar
import uuid
from datetime import datetime, timedelta
from typing import List

from models import (
    EndCount,
    EndTime,
    RepeatConfig,
    TaskInstance,
    TaskState,
    TaskTemplate,
)


def safe_replace_month(dt: datetime, year: int, month: int) -> datetime:
    last_day = calendar.monthrange(year, month)[1]
    day = min(dt.day, last_day)
    return dt.replace(year=year, month=month, day=day)


settings = {"lookahead_days": 300}


def get_next_weekday(current: int, allowed: list[int]) -> int:
    for i in range(1, 8):
        nxt = (current + i) % 7
        if nxt in allowed:
            return nxt
    raise ValueError("no valid weekday")


def generate_next_time(from_time: datetime, repeat: RepeatConfig) -> datetime:
    if repeat.frequency == "day":
        return from_time + timedelta(days=1)
    elif repeat.frequency == "week" and repeat.weekdays:
        current = from_time.weekday()
        next_day = get_next_weekday(current, repeat.weekdays)

        delta = (next_day - current) % 7 or 7
        return from_time + timedelta(days=delta)
    elif repeat.frequency == "month":
        if repeat.monthly == "date":
            year = from_time.year
            month = from_time.month + repeat.interval

            year += (month - 1) // 12
            month = (month - 1) % 12 + 1
            return safe_replace_month(from_time, year, month)
        elif repeat.monthly == "day":
            # find what day it is e.g. Monday
            # find what count it is e.g. second Monday
            # find next instance e.g. next month second Monday
            day = from_time.weekday()
            occurrence = (from_time.day - 1) // 7  # +1
            total_months = from_time.month + repeat.interval
            new_year = from_time.year + (total_months - 1) // 12
            new_month = (total_months - 1) % 12 + 1
            new = from_time.replace(year=new_year, month=new_month, day=1)
            new += timedelta(days=(occurrence) * 7)
            days_to_add = (day - new.weekday()) % 7
            new += timedelta(days=days_to_add)
            return new
    elif repeat.frequency == "year":
        year = from_time.year + repeat.interval
        return from_time.replace(year=year)
    else:
        raise ValueError("invalid frequency")


def get_count(template_id) -> int:
    pass  # TODO: getch from DB
    return 0


def generate_tasks(t: TaskTemplate) -> List[TaskInstance]:
    now = datetime.now()
    lookahead_end_time = now + timedelta(days=settings["lookahead_days"])
    if not t.is_active:
        return []
    cursor = t.generated_upto or t.repeat.start

    tasks: List[TaskInstance] = []
    instance_count = get_count(t.id)
    if not t.generated_upto:
        tasks.append(
            TaskInstance(
                id=uuid.uuid4().int,
                template_id=t.id,
                time=t.repeat.start,
                state=TaskState.PENDING,
                modified=False,
                deleted=False,
            )
        )
        instance_count += 1

    while True:
        if t.repeat.end and isinstance(t.repeat.end, EndCount):
            if instance_count >= t.repeat.end.value:
                break

        next_time = generate_next_time(cursor, t.repeat)

        if t.repeat.end and isinstance(t.repeat.end, EndTime):
            if next_time > t.repeat.end.value:
                break

        if next_time > lookahead_end_time:
            break

        tasks.append(
            TaskInstance(
                id=uuid.uuid4().int,
                template_id=t.id,
                time=next_time,
                state=TaskState.PENDING,
                modified=False,
                deleted=False,
            )
        )
        instance_count += 1
        cursor = next_time

    # TODO: do this after successful insertion of Instances
    t.generated_upto = cursor
    return tasks
