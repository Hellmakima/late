# from late.utils import _new_task_instance_id
from datetime import datetime
from enum import Enum
from typing import Literal, List
from random import getrandbits
from datetime import datetime, timedelta

import calendar

from pydantic import BaseModel, field_validator, model_validator, Field


def _new_task_instance_id() -> int:
    return getrandbits(9)


class Settings(BaseModel):
    lookahead_days: int = 30

    @classmethod
    def load_settings_json(cls, path: str) -> "Settings":
        with open(path, "r") as f:
            return cls.model_validate_json(f.read())

    # @classmethod
    # @field_validator("lookahead_days")
    # def validate_lookahead_days(cls, v):
    #     if v <= 1:
    #         raise ValueError("lookahead_days must be > 1")
    #     return v


class EndCount(BaseModel):
    type: Literal["count"]
    value: int


class EndTime(BaseModel):
    type: Literal["time"]
    value: datetime


RepeatEnd = EndCount | EndTime


class Week(int, Enum):
    WEEK1 = 0
    WEEK2 = 1
    WEEK3 = 2
    WEEK4 = 3
    LASTWEEK = -1


class SubTask(BaseModel):
    name: str


class Task(BaseModel):
    id: int = Field(default_factory=_new_task_instance_id)
    name: str = Field(max_length=255, min_length=1)
    desc: str | None = Field(max_length=255, default=None)
    is_active: bool = True
    next_occurrence: datetime = Field(default_factory=datetime.now)
    expiry: datetime = Field(default_factory=datetime.now)
    sub_tasks: List[SubTask] | None = None
    complete_count: int = 0
    start: datetime
    interval: int
    frequency: Literal[
        "day",
        "week",
        "month",
        "year",
    ]
    weekdays: list[int] | None = None
    monthly_mode: Literal["date"] | Week | None = None
    end: RepeatEnd | None = None

    @field_validator("interval")
    @classmethod
    def validate_interval(cls, v):
        if v <= 0:
            raise ValueError("interval must be > 0")
        return v

    @field_validator("weekdays")
    @classmethod
    def validate_weekdays(cls, v):
        if v is None:
            return v
        for day in v:
            if day < 0 or day > 6:
                raise ValueError(
                    "weekdays must be integers from 0 (monday) to 6 (sunday)"
                )
        v = list(set(v))
        v.sort()
        return v

    @model_validator(mode="after")
    def validate_rules(self):
        if self.frequency == "week" and self.weekdays is None:
            raise ValueError("weekly frequency requires weekdays")

        if self.frequency != "week" and self.weekdays:
            raise ValueError("weekdays only allowed for weekly frequency")

        if self.frequency == "month" and self.monthly_mode is None:
            raise ValueError("monthly frequency requires monthly mode")

        if self.frequency != "month" and self.monthly_mode:
            raise ValueError("monthly_mode only allowed for monthly frequency")

        return self

    def model_post_init(self, __context):
        """initialize all the values for the task object"""
        now = datetime.now()
        if self.frequency == "day" and self.interval == 1:
            cursor = self.start
            while cursor.replace(hour=23, minute=59, second=0, microsecond=0) < now:
                cursor = cursor + timedelta(days=self.interval)
            self.next_occurrence = cursor
            self.expiry = cursor.replace(hour=23, minute=59, second=0, microsecond=0)
        else:
            self.next_occurrence = self.start
            self.expiry = self.generate_next_time(self.start)
            while self.expiry < now:
                self.next_occurrence = self.expiry
                self.expiry = self.generate_next_time(self.next_occurrence)

    def safe_replace_month(
        self, dt: datetime, year: int, month: int
    ) -> datetime:
        """puts 28/29/30 if date is absent in given month"""
        start_date = self.start.day
        last_day = calendar.monthrange(year, month)[1]
        day = min(start_date, last_day)
        return dt.replace(year=year, month=month, day=day)

    def safe_replace_year(self, dt: datetime, year: int) -> datetime:
        """Keeps Feb 29 recurrences valid by falling back to Feb 28 on non-leap years."""
        if dt.month == 2 and dt.day == 29 and not calendar.isleap(year):
            return dt.replace(year=year, day=28)
        return dt.replace(year=year)

    def get_next_weekday(self, current: int, allowed: list[int]) -> int:
        for i in range(1, 8):
            nxt = (current + i) % 7
            if nxt in allowed:
                return nxt
        raise ValueError("no valid weekday")

    def generate_next_time(self, from_time: datetime) -> datetime:
        match self.frequency:
            case "day":
                return from_time + timedelta(days=self.interval)
            case "week":
                assert self.weekdays is not None
                current = from_time.weekday()
                next_day = self.get_next_weekday(current, self.weekdays)

                delta = (next_day - current) % 7 or 7
                if current > next_day:
                    delta += (self.interval - 1) * 7
                return from_time + timedelta(days=delta)
            case "month":
                if self.monthly_mode == "date":
                    year = from_time.year
                    month = from_time.month + self.interval

                    year += (month - 1) // 12
                    month = (month - 1) % 12 + 1
                    return self.safe_replace_month(
                        from_time, year, month
                    )
                elif isinstance(self.monthly_mode, Week):
                    day = from_time.weekday()
                    total_months = from_time.month + self.interval
                    new_year = from_time.year + (total_months - 1) // 12
                    new_month = (total_months - 1) % 12 + 1
                    new = from_time.replace(year=new_year, month=new_month, day=1)
                    occurrence = self.monthly_mode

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
                year = from_time.year + self.interval
                return self.safe_replace_year(from_time, year)

    def advance_schedule(self):
        """advance to the next occurrence without counting it."""
        if self.frequency == "day" and self.interval == 1:
            # keep start's time-of-day so manual reschedules don't drift the schedule
            next_date = self.next_occurrence.date() + timedelta(days=1)
            self.next_occurrence = datetime.combine(
                next_date, self.start.time()
            )
            self.expiry = self.next_occurrence.replace(
                hour=23, minute=59, second=0, microsecond=0
            )
        else:
            self.next_occurrence = self.expiry
            self.expiry = self.generate_next_time(self.next_occurrence)

    def mark_done(self):
        self.advance_schedule()
        self.complete_count += 1
