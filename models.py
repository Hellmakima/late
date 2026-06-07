from datetime import datetime
from enum import Enum
from typing import Literal

from pydantic import BaseModel, field_validator, model_validator


class EndCount(BaseModel):
    type: Literal["count"]
    value: int


class EndTime(BaseModel):
    type: Literal["time"]
    value: datetime


RepeatEnd = EndCount | EndTime
Weekday = Literal[
    "sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday"
]


class RepeatConfig(BaseModel):
    start: datetime
    interval: int | None
    frequency: (
        Literal[
            "day",
            "week",
            "month",
            "year",
        ]
        | None
    )
    weekdays: list[Weekday] | None
    monthly: Literal["date", "day"] | None
    end: RepeatEnd | None

    @field_validator("interval")
    @classmethod
    def validate_interval(cls, v):
        if v <= 0:
            raise ValueError("interval must be > 0")
        return v

    @field_validator("start")
    @classmethod
    def validate_start(cls, v):
        if v <= datetime.now():
            raise ValueError("start must be in the future")
        return v

    @model_validator(mode="after")
    def validate_rules(self):
        if (self.frequency is None) != (self.weekdays is None):
            raise ValueError("frequency and weekdays must both be set or both be None")

        if self.frequency == "week":
            if not self.weekdays:
                raise ValueError("weekly frequency requires weekdays")

        if self.frequency == "month":
            if self.monthly is None:
                raise ValueError("monthly frequency requires monthly mode")

        if self.frequency != "week" and self.weekdays:
            raise ValueError("weekdays only allowed for weekly frequency")

        if self.frequency != "month" and self.monthly:
            raise ValueError("monthly only allowed for monthly frequency")

        return self


class TaskTemplate(BaseModel):
    id: int
    name: str
    desc: str | None
    is_active: bool
    repeat: RepeatConfig
    generated_upto: datetime


class TaskState(int, Enum):
    PENDING = 0
    SKIPPED = 1
    DONE = 2
    EXCELLED = 3


class TaskInstance(BaseModel):
    id: int
    template_id: int
    time: datetime
    state: TaskState
    modified: bool
    deleted: bool
