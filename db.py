from typing import Iterable

from sqlmodel import Session, SQLModel, create_engine, select, func, col

from models import TaskInstance, TaskTemplate

engine = create_engine("sqlite:///database.db")
SQLModel.metadata.create_all(engine)


def insert_task_instances(t: Iterable[TaskInstance]):
    with Session(engine) as session:
        session.add_all(t)
        session.commit()


def get_instances(id: int) -> Iterable[TaskInstance]:
    with Session(engine) as session:
        statement = select(TaskInstance).where(TaskInstance.template_id == id)
        tasks = session.exec(statement)
        return tasks

def get_instance_count(id: int) -> int:
    with Session(engine) as session:
        statement = select(func.count(col(TaskInstance.id))).where(
            TaskInstance.template_id == id,
            TaskInstance.deleted == False
        )
        return int(session.exec(statement).one())


def insert_task_template(t: TaskTemplate):
    with Session(engine) as session:
        session.add(t)
        session.commit()
