from datetime import datetime

from db import update_template
from models import EndCount, RepeatConfig, TaskTemplate

t = TaskTemplate(
    id=1,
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
update_template(2, t)
