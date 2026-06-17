from datetime import datetime
from typing import List

import questionary
from questionary import Choice, ValidationError, Validator

from db import Session, engine
from models import RepeatConfig, TaskTemplate, Week
from utils import generate_tasks

now = datetime.now()

name = questionary.text("Name", validate=lambda x: len(x) > 0, default="test").ask()
desc = questionary.text(
    "Description",
).ask()


class TimeValidator(Validator):
    def validate(self, document):
        try:
            datetime.strptime(document.text, "%Y-%m-%d %H:%M")
        except Exception:
            raise ValidationError(
                message="Invalid format. Use YYYY-MM-DD HH:MM",
                cursor_position=len(document.text),
            )


start = questionary.text(
    "Start time:",
    default=now.strftime("%Y-%m-%d %H:%M"),
    validate=TimeValidator,
).ask()

if not start:
    exit()

interval = questionary.text(
    "Interval:",
    default="1",
    validate=lambda x: (x.isdigit() and int(x) > 0) or "Enter a positive integer",
).ask()

if not interval:
    exit()
interval = int(interval)

frequency = questionary.select(
    "Frequency", choices=["day", "week", "month", "year"]
).ask()

monthly_repeat = None

weekdays_list = [
    "Monday",
    "Tuesday",
    "Wednesday",
    "Thursday",
    "Friday",
    "Saturday",
    "Sunday",
]

weekday = now.weekday()
weekdays: List[int] = []
monthly_mode = None

if frequency == "week":
    weekdays_str = questionary.checkbox(
        "Repeat",
        choices=[
            Choice("Monday", checked=weekday == 0),
            Choice("Tuesday", checked=weekday == 1),
            Choice("Wednesday", checked=weekday == 2),
            Choice("Thursday", checked=weekday == 3),
            Choice("Friday", checked=weekday == 4),
            Choice("Saturday", checked=weekday == 5),
            Choice("Sunday", checked=weekday == 6),
        ],
    ).ask()

    weekdays = [weekdays_list.index(i) for i in weekdays_str]


elif frequency == "month":
    week_number = (now.day - 1) // 7

    match week_number:
        case 0:
            week_number = "First"
        case 1:
            week_number = "Second"
        case 2:
            week_number = "Third"
        case 3:
            week_number = "Fourth"
        case 4:
            week_number = "Last"
    monthly_mode = questionary.select(
        "Repeat",
        choices=[
            Choice(f"Every {interval} month on {now.day}", value="date"),
            Choice(
                f"{week_number} {weekdays_list[weekday]} of every {interval} month",
                value="day",
            ),
        ],
    ).ask()
    if monthly_mode == "day":
        if week_number == 0:
            monthly_mode = Week.WEEK1
        elif week_number == 1:
            monthly_mode = Week.WEEK2
        elif week_number == 2:
            monthly_mode = Week.WEEK3
        elif week_number == 3:
            monthly_mode = Week.WEEK4
        else:
            monthly_mode = Week.LASTWEEK

    elif monthly_mode == "date":
        monthly_mode = "date"

r = RepeatConfig(
    start=start,
    interval=interval,
    frequency=frequency,
    weekdays=weekdays if frequency == "week" else None,
    monthly_mode=monthly_mode if frequency == "month" else None,
    end=None,
)

task = TaskTemplate(id=4, name=name, is_active=True, repeat=r)

t = generate_tasks(task)
with Session(engine) as session:
    session.add(task)
    session.add_all(t)
    session.commit()
print(f"added {len(t)} new tasks")
