# Temporary tests
# ruff: noqa: F401
from datetime import datetime

from db import insert_instances, insert_template, update_instance, update_template
from models import EndCount, RepeatConfig, TaskTemplate
from utils import generate_tasks

t = TaskTemplate(
    id=101,
    name="test",
    is_active=True,
    generated_upto=None,
    repeat=RepeatConfig(
        frequency="week",
        interval=2,
        start=datetime(2027, 1, 1, 9, 0),
        weekdays=[0, 1],
        monthly_mode=None,
        end=EndCount(type="count", value=8),
    ),
)
l = generate_tasks(t)
print(l)
a = l[0].model_copy()
insert_template(t)
insert_instances(l)
# update_template(2, t)
# print(l)
print(a)
update_instance(a)
