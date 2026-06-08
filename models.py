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


class RepeatConfig(BaseModel):
    start: datetime
    interval: int
    frequency: (
        Literal[
            "day",
            "week",
            "month",
            "year",
        ]
    )
    weekdays: list[int] | None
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
        now = datetime.now()
        if v <= now:
                raise ValueError("start must be in the future")
        return v

    @field_validator("weekdays")
    @classmethod
    def validate_weekdays(cls, v):
        if v is None:
            return v
        for day in v:
            if day < 0 or day > 6:
                raise ValueError("weekdays must be between 0 and 6")
        v = list(set(v))
        v.sort()
        return v

    @model_validator(mode="after")
    def validate_rules(self):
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
    '''
    generated_upto is None only on Template creation.
    '''
    id: int
    name: str
    desc: str | None
    is_active: bool
    repeat: RepeatConfig
    generated_upto: datetime | None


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
