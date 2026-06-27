# from random import getrandbits
from datetime import datetime, timedelta
from unittest.mock import patch

from pydantic.type_adapter import R
import pytest

from models import EndCount, EndTime, RepeatConfig, TaskTemplate
from utils import generate_tasks

CASES = [
    {
        "name": "every_second_monday_and_tuesday",
        "template": TaskTemplate(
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
        ),
        "existing_count": 0,
        "now": datetime(2027, 1, 1, 0, 0),
        "expected_times": [
            datetime(2027, 1, 1, 9, 0),
            datetime(2027, 1, 11, 9, 0),
            datetime(2027, 1, 12, 9, 0),
            datetime(2027, 1, 25, 9, 0),
            datetime(2027, 1, 26, 9, 0),
            datetime(2027, 2, 8, 9, 0),
            datetime(2027, 2, 9, 9, 0),
            datetime(2027, 2, 22, 9, 0),
        ],
    },
    {
        "name": "every_third_day",
        "template": TaskTemplate(
            id=1,
            name="test",
            is_active=True,
            generated_upto=None,
            repeat=RepeatConfig(
                frequency="day",
                interval=3,
                start=datetime(2027, 1, 1, 9, 0),
                weekdays=None,
                monthly_mode=None,
                end=EndCount(type="count", value=8),
            ),
        ),
        "existing_count": 0,
        "now": datetime(2027, 1, 1, 0, 0),
        "expected_times": [
            datetime(2027, 1, 1, 9, 0) + timedelta(days=3 * i) for i in range(8)
        ],
    },
    {
        "name": "30th_of every_3rd_month",
        "template": TaskTemplate(
            id=1,
            name="test",
            is_active=True,
            generated_upto=None,
            repeat=RepeatConfig(
                frequency="month",
                interval=3,
                start=datetime(2026, 11, 30, 9, 0),
                weekdays=None,
                monthly_mode="date",
                end=EndCount(type="count", value=8),
            ),
        ),
        "existing_count": 0,
        "now": datetime(2027, 1, 1, 0, 0),
        "expected_times": [
            datetime(2026, 11, 30, 9, 0),
            datetime(2027, 2, 28, 9, 0),
            datetime(2027, 5, 30, 9, 0),
            datetime(2027, 8, 30, 9, 0),
            datetime(2027, 11, 30, 9, 0),
            datetime(2028, 2, 29, 9, 0),
            datetime(2028, 5, 30, 9, 0),
            datetime(2028, 8, 30, 9, 0),
        ],
    },
    {
        "name": "repeat_end_date",
        "template": TaskTemplate(
            name="test",
            desc=None,
            is_active=True,
            generated_upto=None,
            repeat=RepeatConfig(
                start=datetime(2027, 1, 1, 9, 0),
                interval=4,
                frequency="year",
                weekdays=None,
                monthly_mode=None,
                end=EndTime(type="time", value=datetime(2034, 1, 1, 9, 0)),
            ),
        ),
        "existing_count": 0,
        "now": datetime(2027, 1, 1, 0, 0),
        "expected_times": [
            datetime(2027, 1, 1, 9, 0),
            datetime(2031, 1, 1, 9, 0),
        ],
    }
]


@pytest.mark.parametrize("case", CASES, ids=lambda c: c["name"])
def test_generate_tasks(case):
    template = case["template"]

    with (
        patch("utils.datetime") as mock_datetime,
        patch("utils.get_count") as mock_count,
        patch("utils._new_task_instance_id") as mock_id,
        patch("utils.settings") as mock_settings,
    ):
        mock_datetime.now.return_value = case["now"]
        mock_count.return_value = case["existing_count"]
        mock_settings.lookahead_days = 3000

        mock_id.side_effect = range(1, 100)

        tasks = generate_tasks(template)

    [print(t.time.strftime("%Y-%m-%d %H:%M:%S %A")) for t in tasks]

    assert [t.time for t in tasks] == case["expected_times"]

    assert all(t.template_id == template.id for t in tasks)
    assert all(not t.modified for t in tasks)
    assert all(not t.deleted for t in tasks)
