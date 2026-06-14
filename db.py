from __future__ import annotations

import json
from contextlib import contextmanager
from datetime import datetime
from pathlib import Path
from typing import Iterable

from sqlalchemy import (
	Boolean,
	DateTime,
	Integer,
	String,
	Text,
	create_engine,
	func,
	select,
)
from sqlalchemy.engine import Engine
from sqlalchemy.orm import DeclarativeBase, Mapped, Session, mapped_column
from typing_extensions import Generator

from models import RepeatConfig, TaskInstance, TaskState, TaskTemplate


DB_PATH = Path(__file__).with_name("tasks.sqlite3")
DATABASE_URL = f"sqlite:///{DB_PATH}"


class Base(DeclarativeBase):
	pass


class TaskTemplateRow(Base):
	__tablename__ = "task_templates"

	id: Mapped[int] = mapped_column(Integer, primary_key=True)
	name: Mapped[str] = mapped_column(String(255), nullable=False)
	desc: Mapped[str | None] = mapped_column(Text, nullable=True)
	generated_upto: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)
	is_active: Mapped[bool] = mapped_column(Boolean, nullable=False, default=True)
	repeat: Mapped[str] = mapped_column(Text, nullable=False)


class TaskInstanceRow(Base):
	__tablename__ = "task_instances"

	id: Mapped[int] = mapped_column(Integer, primary_key=True)
	template_id: Mapped[int] = mapped_column(Integer, nullable=False, index=True)
	state: Mapped[int] = mapped_column(Integer, nullable=False)
	time: Mapped[datetime] = mapped_column(DateTime, nullable=False, index=True)
	deleted: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
	modified: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)


_ENGINE: Engine | None = None


def get_engine() -> Engine:
	global _ENGINE
	if _ENGINE is None:
		_ENGINE = create_engine(DATABASE_URL, future=True)
	return _ENGINE


def init_db() -> None:
	engine = get_engine()
	Base.metadata.create_all(engine)


@contextmanager
def transaction_session() -> Generator[Session]:
	"""Yield a session wrapped in a single atomic transaction."""
	init_db()
	with Session(get_engine()) as session:
		with session.begin():
			yield session


def _serialize_repeat(repeat: RepeatConfig) -> str:
	return json.dumps(repeat.model_dump(mode="json"))


def _deserialize_repeat(value: str) -> RepeatConfig:
	return RepeatConfig.model_validate(json.loads(value))


def upsert_template(template: TaskTemplate) -> None:
	with transaction_session() as session:
		row = session.get(TaskTemplateRow, template.id)
		if row is None:
			row = TaskTemplateRow(id=template.id)
			session.add(row)

		row.name = template.name
		row.desc = template.desc
		row.generated_upto = template.generated_upto
		row.is_active = template.is_active
		row.repeat = _serialize_repeat(template.repeat)


def get_template(template_id: int) -> TaskTemplate | None:
	init_db()
	with Session(get_engine()) as session:
		row = session.get(TaskTemplateRow, template_id)
		if row is None:
			return None
		return TaskTemplate(
			id=row.id,
			name=row.name,
			desc=row.desc,
			is_active=row.is_active,
			repeat=_deserialize_repeat(row.repeat),
			generated_upto=row.generated_upto,
		)


def list_templates(active_only: bool = False) -> list[TaskTemplate]:
	init_db()
	with Session(get_engine()) as session:
		stmt = select(TaskTemplateRow)
		if active_only:
			stmt = stmt.where(TaskTemplateRow.is_active.is_(True))
		rows = session.scalars(stmt).all()
		return [
			TaskTemplate(
				id=row.id,
				name=row.name,
				desc=row.desc,
				is_active=row.is_active,
				repeat=_deserialize_repeat(row.repeat),
				generated_upto=row.generated_upto,
			)
			for row in rows
		]


def update_template_generated_upto(template_id: int, generated_upto: datetime) -> None:
	with transaction_session() as session:
		row = session.get(TaskTemplateRow, template_id)
		if row is None:
			return
		row.generated_upto = generated_upto


def insert_instances(instances: Iterable[TaskInstance]) -> int:
	rows = [
		TaskInstanceRow(
			id=i.id,
			template_id=i.template_id,
			state=int(i.state),
			time=i.time,
			deleted=i.deleted,
			modified=i.modified,
		)
		for i in instances
	]

	if not rows:
		return 0

	with transaction_session() as session:
		session.add_all(rows)
	return len(rows)


def save_generated_instances(
	template_id: int,
	generated_upto: datetime,
	instances: Iterable[TaskInstance],
) -> int:
	"""Atomically insert instances and advance template.generated_upto."""
	rows = [
		TaskInstanceRow(
			id=i.id,
			template_id=i.template_id,
			state=int(i.state),
			time=i.time,
			deleted=i.deleted,
			modified=i.modified,
		)
		for i in instances
	]

	with transaction_session() as session:
		if rows:
			session.add_all(rows)

		row = session.get(TaskTemplateRow, template_id)
		if row is None:
			raise ValueError(f"template not found: {template_id}")
		row.generated_upto = generated_upto

	return len(rows)


def get_instance_count(template_id: int) -> int:
	init_db()
	with Session(get_engine()) as session:
		stmt = select(func.count(TaskInstanceRow.id)).where(
			TaskInstanceRow.template_id == template_id,
			TaskInstanceRow.deleted.is_(False),
		)
		return int(session.scalar(stmt) or 0)


def list_instances(template_id: int | None = None) -> list[TaskInstance]:
	init_db()
	with Session(get_engine()) as session:
		stmt = select(TaskInstanceRow).where(TaskInstanceRow.deleted.is_(False))
		if template_id is not None:
			stmt = stmt.where(TaskInstanceRow.template_id == template_id)

		rows = session.scalars(stmt).all()
		return [
			TaskInstance(
				id=row.id,
				template_id=row.template_id,
				time=row.time,
				state=TaskState(row.state),
				modified=row.modified,
				deleted=row.deleted,
			)
			for row in rows
		]
