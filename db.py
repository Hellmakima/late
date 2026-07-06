from typing import Iterable

from sqlalchemy import event
from sqlmodel import Session, SQLModel, col, create_engine, delete, func, select

from models import TaskInstance, TaskTemplate

engine = create_engine("sqlite:///database.db")


@event.listens_for(engine, "connect")
def set_sqlite_pragma(dbapi_connection, connection_record):
    cursor = dbapi_connection.cursor()
    cursor.execute("PRAGMA foreign_keys=ON")
    cursor.close()


SQLModel.metadata.create_all(engine)

"""
# DB queries

| Query        | Template | Instance |
| ------------ | -------- | -------- |
| select 1     | no       | no       |
| select all   | yes      | yes      |
| select where | no       | no       |
| insert 1     | yes      | no       |
| insert many  | yes      | yes      |
| update 1     | yes      | yes      |
| update many  | no       | yes      |
| delete 1     | yes      | yes      |
| delete many  | no       | yes      |
| count (*)    | no       | yes      |
"""


# Task Templates
def get_all_templates() -> Iterable[TaskTemplate]:
    with Session(engine) as session:
        statement = select(TaskTemplate)
        templates = session.exec(statement).all()
        return templates


def insert_template(t: TaskTemplate):
    with Session(engine) as session:
        session.add(t)
        session.commit()


def insert_templates(t: Iterable[TaskTemplate]):
    with Session(engine) as session:
        session.add_all(t)
        session.commit()


def update_template(id: int, t: TaskTemplate):
    with Session(engine) as session:
        # TODO: check if exists
        stmt = delete(TaskInstance).where(TaskInstance.template_id == id)  # type: ignore[arg-type]
        session.exec(stmt)

        stmt = delete(TaskTemplate).where(TaskTemplate.id == id)  # type: ignore[arg-type]
        session.exec(stmt)

        session.add(t)
        session.commit()


def delete_template(id: int):
    with Session(engine) as session:
        # TODO: check if exists
        stmt = delete(TaskInstance).where(TaskInstance.template_id == id)  # type: ignore[arg-type]
        session.exec(stmt)

        stmt = delete(TaskTemplate).where(TaskTemplate.id == id)  # type: ignore[arg-type]
        session.exec(stmt)

        session.commit()


# Task Instance
def get_instances(id: int) -> Iterable[TaskInstance]:
    with Session(engine) as session:
        statement = select(TaskInstance).where(TaskInstance.template_id == id)
        tasks = session.exec(statement).all()
        return tasks


def insert_instances(t: Iterable[TaskInstance]):
    with Session(engine) as session:
        session.add_all(t)
        session.commit()


def update_instance(t: TaskInstance):
    print(t.id)
    with Session(engine) as session:
        # stmt = delete(TaskTemplate).where(TaskTemplate.id == id)  # type: ignore[arg-type]
        stmt = select(TaskInstance).where(TaskInstance.id == t.id)
        result = session.exec(stmt)
        task = result.one()
        task.modified = True
        task.deleted = t.deleted
        task.state = t.state
        session.add(task)
        session.commit()


def get_instance_count(id: int) -> int:
    with Session(engine) as session:
        statement = select(func.count(col(TaskInstance.id))).where(
            TaskInstance.template_id == id, not TaskInstance.deleted
        )
        return int(session.exec(statement).one())
