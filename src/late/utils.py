from datetime import datetime, timedelta
from typing import List
from late.models import (
    EndCount,
    EndTime,
    Task,
    Task,
    Week,
)

import json
from late.models import Task


def _iso(obj):
    """datetimes go out as ISO 8601 ("2026-10-21T04:00:00"), same as the
    rust app writes them. str(datetime) would use a space instead."""
    if isinstance(obj, datetime):
        return obj.isoformat()
    raise TypeError(f"Object of type {type(obj).__name__} is not JSON serializable")


def load_tasks() -> dict[int, Task]:
    data = None
    with open("tasks.json", "r", encoding="utf-8") as f:
        data = json.load(f)

    tasks: dict[int, Task] = {}

    for schedule in data.get("schedules", []):
        for task in schedule.get("tasks", []):
            task["frequency"] = schedule["frequency"]
            task["monthly_mode"] = schedule.get("monthly_mode", None)
            task["interval"] = schedule.get("interval", None)
            task["end"] = schedule.get("end", None)
            t = Task.model_validate(task)
            tasks[t.id] = t

    return tasks


from collections import defaultdict
import json


def save_tasks(tasks: dict[int, Task]) -> None:
    schedules = defaultdict(list)

    for task in tasks.values():
        key = (
            task.frequency,
            task.monthly_mode,
            task.interval,
            task.end,
        )

        schedules[key].append(task)

    data = {"schedules": []}

    for (
        frequency,
        monthly_mode,
        interval,
        end,
    ), grouped_tasks in schedules.items():
        schedule = {
            "frequency": frequency,
            "interval": interval,
            "end": end,
            "tasks": [],
        }

        if monthly_mode is not None:
            schedule["monthly_mode"] = monthly_mode

        for task in grouped_tasks:
            task_data = task.model_dump()

            # remove schedule properties
            task_data.pop("frequency", None)
            task_data.pop("monthly_mode", None)
            task_data.pop("interval", None)
            task_data.pop("end", None)

            schedule["tasks"].append(task_data)

        data["schedules"].append(schedule)

    order = {"day": 0, "week": 1, "month": 2, "year": 3}

    data["schedules"].sort(
        key=lambda x: (order.get(x["frequency"], 999), x.get("interval", 999))
    )
    for schedule in data["schedules"]:
        schedule["tasks"].sort(key=lambda x: x["start"].time())

    # remove useless data
    def remove_nulls(obj):
        if isinstance(obj, dict):
            return {
                k: remove_nulls(v)
                for k, v in obj.items()
                if not (
                    v is None
                    or (k == "complete_count" and v == 0)
                    or (k == "expiry")
                    or (k == "is_active" and v == True)
                    or (k == "id")
                )
            }
        elif isinstance(obj, list):
            return [remove_nulls(item) for item in obj]
        return obj

    data = remove_nulls(data)
    data_json = json.dumps(data, indent=2, default=_iso, ensure_ascii=False)

    with open("tasks.json", "w", encoding="utf-8") as f:
        f.write(data_json)


if __name__ == "__main__":
    print("main")
    tasks = load_tasks()
    if not tasks:
        print("No tasks loaded")
    for task in tasks.values():
        print(task.model_dump_json(indent=2))
    save_tasks(tasks)
