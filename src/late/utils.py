from datetime import datetime, timedelta
from typing import List

from late.models import (
    EndCount,
    EndTime,
    Settings,
    Task,
    Task,
    Week,
)

import json
from late.models import Task


settings = Settings.load_settings_json("config.json")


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


def load_tasks() -> dict[int, Task]:
    data = None
    with open("tasks.json", "r", encoding="utf-8") as f:
        data = json.load(f)

    tasks: dict[int, Task] = {}

    for schedule in data.get("schedules", []):
        for task in schedule.get("tasks", []):
            task["frequency"] = schedule["frequency"]
            task["monthly_mode"] = schedule.get("monthly_mode", None)
            task["weekdays"] = schedule.get("weekdays", None)
            task["weekdays"] = schedule.get("weekdays", None)
            task["interval"] = schedule["interval"]
            task["end"] = schedule["end"]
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
            tuple(task.weekdays or []),
            task.interval,
            task.end,
        )

        schedules[key].append(task)

    data = {"schedules": []}

    for (
        frequency,
        monthly_mode,
        weekdays,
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

        if weekdays:
            schedule["weekdays"] = list(weekdays)

        for task in grouped_tasks:
            task_data = task.model_dump()

            # remove schedule properties
            task_data.pop("frequency", None)
            task_data.pop("monthly_mode", None)
            task_data.pop("weekdays", None)
            task_data.pop("interval", None)
            task_data.pop("end", None)

            schedule["tasks"].append(task_data)

        data["schedules"].append(schedule)

    # remove useless data
    def remove_nulls(obj):
        if isinstance(obj, dict):
            return {
                k: remove_nulls(v)
                for k, v in obj.items()
                if not (
                    v is None
                    or ( k == "complete_count" and v == 0 )
                    or ( k == "expiry" )
                    or ( k == "is_active" and v == True )
                    or ( k == "next_occurrence" )
                )
            }
        elif isinstance(obj, list):
            return [remove_nulls(item) for item in obj]
        return obj
    
    data = remove_nulls(data)
    data_json = json.dumps(data, indent=2, default=str)

    with open("tasks2.json", "w", encoding="utf-8") as f:
        f.write(data_json)


if __name__ == "__main__":
    print("main")
    tasks = load_tasks()
    if not tasks:
        print("No tasks loaded")
    for task in tasks.values():
        print(task.model_dump_json(indent=2))
    save_tasks(tasks)
