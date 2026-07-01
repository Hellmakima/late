from typing import Iterable

from sqlmodel import Session, SQLModel, col, create_engine, delete, func, select

from models import TaskInstance, TaskTemplate

engine = create_engine("sqlite:///database.db")
SQLModel.metadata.create_all(engine)


# Task Templates
def get_all_templates() -> Iterable[TaskTemplate]:
    with Session(engine) as session:
        statement = select(TaskTemplate)
        templates = session.exec(statement)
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


def get_instances(id: int) -> Iterable[TaskInstance]:
    with Session(engine) as session:
        statement = select(TaskInstance).where(TaskInstance.template_id == id)
        tasks = session.exec(statement)
        return tasks


def insert_instances(t: Iterable[TaskInstance]):
    with Session(engine) as session:
        session.add_all(t)
        session.commit()


def update_instance(id: int, t: TaskInstance):
    # TODO: check if exists
    with Session(engine) as session:
        stmt = delete(TaskTemplate).where(TaskTemplate.id == id)  # type: ignore[arg-type]
        session.exec(stmt)

        session.add(t)
        session.commit()


def get_instance_count(id: int) -> int:
    with Session(engine) as session:
        statement = select(func.count(col(TaskInstance.id))).where(
            TaskInstance.template_id == id, not TaskInstance.deleted
        )
        return int(session.exec(statement).one())
