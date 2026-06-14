from datetime import datetime, timedelta

from db import list_templates, save_generated_instances, upsert_template
from models import EndCount, RepeatConfig, TaskTemplate, Week
from utils import generate_tasks


def get_next_template_id() -> int:
    templates = list_templates()
    if not templates:
        return 1
    return max(t.id for t in templates) + 1


template_id = get_next_template_id()

r = RepeatConfig(
    start=datetime.now() + timedelta(days=1),
    interval=1,
    frequency="month",
    weekdays=None,
    monthly_mode=Week.LASTWEEK,
    end=EndCount(type="count", value=30),
)

t = TaskTemplate(
    id=template_id,
    desc="Auto-created from main.py",
    name=f"Sample Task {template_id}",
    is_active=True,
    repeat=r,
    generated_upto=None,
)

upsert_template(t)

instances = generate_tasks(t)
inserted = save_generated_instances(
    template_id=t.id,
    generated_upto=t.generated_upto,  # ty:ignore[invalid-argument-type]
    instances=instances,
)

print(f"created template: {t.id}")
print(f"inserted instances: {inserted}")
for task in instances:
    print(task.time)
