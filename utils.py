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


settings = {"lookahead_days": 3}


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
        year = last_generated_time.year
        month = last_generated_time.month + repeat.interval

        year += (month - 1) // 12
        month = (month - 1) % 12 + 1

        return safe_replace_month(last_generated_time, year, month)
    elif repeat.frequency == "year":
        year = last_generated_time.year + repeat.interval
        return last_generated_time.replace(year=year)
    else:
        raise ValueError("invalid frequency")


def generate_tasks(t: TaskTemplate) -> List[TaskInstance]:
    now = datetime.now()
    lookahead_end_time = now + timedelta(days=settings["lookahead_days"])
    if not t.is_active:
        return []
    if t.generated_upto and t.generated_upto > lookahead_end_time:
        return []

    tasks: List[TaskInstance] = []
    start = t.repeat.start
    last_generated_time = max(start, t.generated_upto or now)
    while True:
        last_generated_time = generate_next_time(last_generated_time, t.repeat)

        if last_generated_time > lookahead_end_time:
            break
        if t.repeat.end:
            if isinstance(t.repeat.end, EndCount):
                if len(tasks) >= t.repeat.end.value:
                    break
            elif isinstance(t.repeat.end, EndTime):
                pass  # TODO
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
    t.generated_upto = last_generated_time
    return tasks
