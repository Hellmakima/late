from datetime import datetime
from enum import Enum
from typing import Literal

from pydantic import BaseModel, field_validator, model_validator

from sqlmodel import JSON, Column, Field, Relationship, SQLModel, TypeDecorator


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


class RepeatConfig(BaseModel):
    start: datetime
    interval: int
    frequency: Literal[
        "day",
        "week",
        "month",
        "year",
    ]
    weekdays: list[int] | None
    monthly_mode: Literal["date"] | Week | None
    end: RepeatEnd | None

    @field_validator("interval")
    @classmethod
    def validate_interval(cls, v):
        if v <= 0:
            raise ValueError("interval must be > 0")
        return v

    # @field_validator("start")
    # @classmethod
    # def validate_start(cls, v):
    #     now = datetime.now()
    #     if v <= now:
    #         raise ValueError("start must be in the future")
    #     return v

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
        if self.frequency == "week" and self.weekdays is None:
            raise ValueError("weekly frequency requires weekdays")

        if self.frequency != "week" and self.weekdays:
            raise ValueError("weekdays only allowed for weekly frequency")

        if self.frequency == "month" and self.monthly_mode is None:
            raise ValueError("monthly frequency requires monthly mode")

        if self.frequency != "month" and self.monthly_mode:
            raise ValueError("monthly_mode only allowed for monthly frequency")

        return self


class RepeatConfigType(TypeDecorator):
    impl = JSON
    cache_ok = True

    def process_bind_param(self, value, dialect):
        # Python -> SQLite
        if value is None:
            return None

        if isinstance(value, RepeatConfig):
            return value.model_dump(mode="json")

        raise TypeError(f"Expected RepeatConfig, got {type(value)}")

    def process_result_value(self, value, dialect):
        # SQLite -> Python
        if value is None:
            return None

        return RepeatConfig.model_validate(value)


class TaskTemplate(SQLModel, table=True):
    """
    generated_upto is None only on Template creation.
    """

    id: int = Field(default=None, primary_key=True)
    name: str
    desc: str | None = None
    is_active: bool
    repeat: RepeatConfig = Field(sa_column=Column(RepeatConfigType))
    generated_upto: datetime | None = None
    instances: list["TaskInstance"] = Relationship(back_populates="template")


class TaskState(int, Enum):
    PENDING = 0
    SKIPPED = 1
    DONE = 2
    EXCELLED = 3


class TaskInstance(SQLModel, table=True):
    id: int = Field(primary_key=True)
    template_id: int = Field(foreign_key="tasktemplate.id")
    time: datetime
    state: TaskState
    modified: bool
    deleted: bool
    template: TaskTemplate = Relationship(back_populates="instances")
