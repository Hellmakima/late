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



def load_tasks() -> list[Task]:
    config = None
    with open("tasks.json", "r", encoding="utf-8") as f:
        config = json.load(f)

    tasks: list[Task] = []

    for schedule in config.get("schedules", []):
        for task in schedule.get("tasks", []):
            # task.setdefault("id", _new_task_instance_id())
            task["frequency"] = schedule["frequency"]
            task["monthly_mode"] = schedule.get("monthly_mode", None)
            task["weekdays"] = schedule.get("weekdays", None)
            task["weekdays"] = schedule.get("weekdays", None)
            task["interval"] = schedule["interval"]
            task["end"] = schedule["end"]
            tasks.append(Task.model_validate(task))

    return tasks


# if __name__ == "__main__":
#     print("main")
#     tasks = load_tasks()
#     tasks = initiate_tasks(tasks)
#     if not tasks:
#         print("No tasks loaded")
#     for task in tasks:
#         print(task.model_dump_json(indent=2))
