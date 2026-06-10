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


def generate_next_time(last_generated_time: datetime, repeat: RepeatConfig) -> datetime:
    if repeat.frequency == "day":
        return last_generated_time + timedelta(days=1)
    elif repeat.frequency == "week" and repeat.weekdays:
        current = last_generated_time.weekday()
        next_day = get_next_weekday(current, repeat.weekdays)

        delta = (next_day - current) % 7 or 7
        return last_generated_time + timedelta(days=delta)
    elif repeat.frequency == "month":
        if repeat.monthly == "date":
            year = last_generated_time.year
            month = last_generated_time.month + repeat.interval

            year += (month - 1) // 12
            month = (month - 1) % 12 + 1
            return safe_replace_month(last_generated_time, year, month)
        elif repeat.monthly == "day":
            # find what day it is e.g. Monday
            # find what count it is e.g. second Monday
            # find next instance e.g. next month second Monday
            # pass
            day = last_generated_time.weekday()
            occurrence = (last_generated_time.day - 1) // 7 + 1
            new_month = (last_generated_time.month + 1) % 13
            if new_month == 13:
                new_month = 1
            new = last_generated_time.replace(
                day=1 + (occurrence - 1) * 7, month=new_month
            )
            for i in range(8):
                if new.weekday() == day:
                    break
                new += timedelta(days=1)
            return new
    elif repeat.frequency == "year":
        year = last_generated_time.year + repeat.interval
        return last_generated_time.replace(year=year)
    else:
        raise ValueError("invalid frequency")


# def get_last_unmodified_generation_time(template_id) -> datetime:
#     pass  # TODO: use DB query
#     return datetime.now()


def get_count(template_id) -> int:
    pass  # TODO: getch from DB
    return 1


def generate_tasks(t: TaskTemplate) -> List[TaskInstance]:
    now = datetime.now()
    lookahead_end_time = now + timedelta(days=settings["lookahead_days"])
    if not t.is_active:
        return []
    last_generated_time = t.generated_upto or t.repeat.start

    tasks: List[TaskInstance] = []
    instance_count = get_count(t)
    # start = t.repeat.start
    if not t.generated_upto and t.repeat.start > now:
        tasks.append(
            TaskInstance(
                id = uuid.uuid4().int,
                template_id = t.id,
                time = t.repeat.start,
                state = TaskState.PENDING,
                modified = False,
                deleted = False
            )
        )
    while True:
        if t.repeat.end:
            if isinstance(t.repeat.end, EndCount):
                if instance_count >= t.repeat.end.value:
                    break
            elif isinstance(t.repeat.end, EndTime):
                if last_generated_time > t.repeat.end.value:
                    break
        last_generated_time = generate_next_time(last_generated_time, t.repeat)

        if last_generated_time > lookahead_end_time:
            break

        tasks.append(
            TaskInstance(
                id=uuid.uuid4().int,
                template_id=t.id,
                time=last_generated_time,
                state=TaskState.PENDING,
                modified=False,
                deleted=False,
            )
        )
        instance_count += 1

    # TODO: do this after successful insertion of Instances
    t.generated_upto = last_generated_time
    return tasks
