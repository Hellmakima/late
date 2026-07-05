import calendar
from datetime import datetime, timedelta
from random import getrandbits
from typing import List

from models import (
    EndCount,
    EndTime,
    RepeatConfig,
    TaskInstance,
    TaskState,
    TaskTemplate,
    Week,
)


class Settings:
    lookahead_days = 30


settings = Settings()


def safe_replace_month(
    dt: datetime, year: int, month: int, start_date: int
) -> datetime:
    # puts 28/29/30 if date is absent in given month
    last_day = calendar.monthrange(year, month)[1]
    day = min(start_date, last_day)
    return dt.replace(year=year, month=month, day=day)


def safe_replace_year(dt: datetime, year: int) -> datetime:
    # Keeps Feb 29 recurrences valid by falling back to Feb 28 on non-leap years.
    if dt.month == 2 and dt.day == 29 and not calendar.isleap(year):
        return dt.replace(year=year, day=28)
    return dt.replace(year=year)


def get_next_weekday(current: int, allowed: list[int]) -> int:
    for i in range(1, 8):
        nxt = (current + i) % 7
        if nxt in allowed:
            return nxt
    raise ValueError("no valid weekday")


def generate_next_time(from_time: datetime, repeat: RepeatConfig) -> datetime:
    match repeat.frequency:
        case "day":
            return from_time + timedelta(days=repeat.interval)
        case "week":
            assert repeat.weekdays is not None
            current = from_time.weekday()
            next_day = get_next_weekday(current, repeat.weekdays)

            delta = (next_day - current) % 7 or 7
            if current > next_day:
                delta += (repeat.interval - 1) * 7
            return from_time + timedelta(days=delta)
        case "month":
            if repeat.monthly_mode == "date":
                year = from_time.year
                month = from_time.month + repeat.interval

                year += (month - 1) // 12
                month = (month - 1) % 12 + 1
                return safe_replace_month(from_time, year, month, repeat.start.day)
            elif isinstance(repeat.monthly_mode, Week):
                day = from_time.weekday()
                total_months = from_time.month + repeat.interval
                new_year = from_time.year + (total_months - 1) // 12
                new_month = (total_months - 1) % 12 + 1
                new = from_time.replace(year=new_year, month=new_month, day=1)
                occurrence = repeat.monthly_mode

                if occurrence == Week.LASTWEEK:
                    last_day = calendar.monthrange(new_year, new_month)[1]
                    new = from_time.replace(
                        year=new_year,
                        month=new_month,
                        day=last_day,
                    )
                    # move backwards to desired weekday
                    days_back = (new.weekday() - day) % 7
                    return new - timedelta(days=days_back)

                new += timedelta(days=(occurrence) * 7)
                days_to_add = (day - new.weekday()) % 7
                new += timedelta(days=days_to_add)
                return new
            raise ValueError("invalid monthly_mode")
        case "year":
            year = from_time.year + repeat.interval
            return safe_replace_year(from_time, year)


def get_count(template_id) -> int:
    from db import get_instance_count

    return get_instance_count(template_id)


def _new_task_instance_id() -> int:
    return getrandbits(63)


def generate_tasks(t: TaskTemplate) -> List[TaskInstance]:
    if not t.is_active:
        return []

    now = datetime.now()
    lookahead_end_time = now + timedelta(days=settings.lookahead_days)
    start = t.repeat.start

    tasks: List[TaskInstance] = []
    instance_count = get_count(t.id)

    if not t.generated_upto:
        # Create first Instances
        tasks.append(
            TaskInstance(
                id=_new_task_instance_id(),
                template_id=t.id,
                time=start,
                state=TaskState.PENDING,
                modified=False,
                deleted=False,
            )
        )
        instance_count += 1
        t.generated_upto = start

    cursor = t.generated_upto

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
                id=_new_task_instance_id(),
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
