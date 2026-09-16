import calendar
from datetime import datetime, timedelta
from random import getrandbits
from typing import List

from late.models import (
    EndCount,
    EndTime,
    Settings,
    Task,
    Task,
    Week,
)


settings = Settings.load_settings_json("config.json")
print(settings)
print(settings.lookahead_days)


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


def generate_next_time(from_time: datetime, t: Task) -> datetime:
    match t.frequency:
        case "day":
            return from_time + timedelta(days=t.interval)
        case "week":
            assert t.weekdays is not None
            current = from_time.weekday()
            next_day = get_next_weekday(current, t.weekdays)

            delta = (next_day - current) % 7 or 7
            if current > next_day:
                delta += (t.interval - 1) * 7
            return from_time + timedelta(days=delta)
        case "month":
            if t.monthly_mode == "date":
                year = from_time.year
                month = from_time.month + t.interval

                year += (month - 1) // 12
                month = (month - 1) % 12 + 1
                return safe_replace_month(from_time, year, month, t.start.day)
            elif isinstance(t.monthly_mode, Week):
                day = from_time.weekday()
                total_months = from_time.month + t.interval
                new_year = from_time.year + (total_months - 1) // 12
                new_month = (total_months - 1) % 12 + 1
                new = from_time.replace(year=new_year, month=new_month, day=1)
                occurrence = t.monthly_mode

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
            year = from_time.year + t.interval
            return safe_replace_year(from_time, year)


def _new_task_instance_id() -> int:
    return getrandbits(63)


def generate_tasks(t: Task) -> List[Task]:
    if not t.is_active:
        return []

    now = datetime.now()
    lookahead_end_time = now + timedelta(days=settings.lookahead_days)
    start = t.start

    tasks: List[Task] = []
    instance_count = 0  # get_count(t.id)

    if not t.next_occurrence:
        # Create first Instances
        # tasks.append(
        #     Task(
        #         time=start,
        #     )
        # )
        instance_count += 1
        t.next_occurrence = start

    cursor = t.next_occurrence

    # while True:
    #     if t.end and isinstance(t.end, EndCount):
    #         if instance_count >= t.end.value:
    #             break

    #     next_time = generate_next_time(cursor, t)

    #     if t.end and isinstance(t.end, EndTime):
    #         if next_time > t.end.value:
    #             break

    #     if next_time > lookahead_end_time:
    #         break

    #     tasks.append(
    #         Task(
    #             id=_new_task_instance_id(),
    #             time=next_time,
    #             state=TaskState.PENDING,
    #             modified=False,
    #             deleted=False,
    #         )
    #     )
    #     instance_count += 1
    #     cursor = next_time

    # TODO: do this after successful insertion of Instances
    t.next_occurrence = cursor
    return tasks


import json
from late.models import Task


def load_tasks() -> list[Task]:
    config = None
    with open("tasks.json", "r", encoding="utf-8") as f:
        config = json.load(f)

    tasks: list[Task] = []

    for schedule in config.get("schedules", []):
        for task in schedule.get("tasks", []):
            schedule["name"] = task["name"]
            schedule["start"] = task["start"]
            schedule["is_active"] = task.get("is_active", True)
            schedule["id"] = _new_task_instance_id()
            tasks.append(Task.model_validate(schedule))
            schedule["name"] = None
            schedule["start"] = None
            schedule["is_active"] = None
            schedule["id"] = None

    return tasks
    # need to iniciate these instances


if __name__ == "__main__":
    tasks = load_tasks()
    for task in tasks:
        print(task.model_dump_json(indent=2))
