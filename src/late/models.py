from datetime import datetime
from enum import Enum
from typing import Literal, List

from pydantic import BaseModel, field_validator, model_validator, Field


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
    id: str = "0"
    name: str
    desc: str | None = None
    is_active: bool = True
    next_occurrence: datetime | None = None
    expiry: datetime | None = None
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


if __name__ == "__main__":
    import json

    print(
        json.dumps(
            Task(
                name="fuck wife",
                frequency="day",
                interval=1,
                start="2003-09-06 07:00",
            ).model_dump(),
            indent=2,
        )
    )
