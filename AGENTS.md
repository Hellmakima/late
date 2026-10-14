# AGENTS.md

## Project

Late is a minimal Tasks/Todos manager. Recurring tasks repeat on a schedule, can be marked done or discarded. No completion history is tracked, all data lives in a single JSON file and in live memory.

## Tech stack

- Python 3.12+, FastAPI, uvicorn, pydantic v2 (`<2.13` for Termux)
- Frontend: Jinja2 templates, htmx 2, Tailwind (CDN), DaisyUI, Lucide icons
- All FE is HTML templates; no CSS files, minimal inline JS
- Managed with `uv`

## Commands

```bash
uv sync
uv run fastapi src/late/main.py
uv run uvicorn src.late.main:app --reload
uv run python src/late/utils.py   # load + save roundtrip, prints tasks
# run tests
uv run pytest
```

## Structure

```
src/late/
  main.py           # FastAPI app, loads/saves tasks into app.state.tasks
  models.py         # pydantic Task model + scheduling/advance logic
  utils.py          # load_tasks/save_tasks JSON (de)serialization (tasks.json -> tasks2.json)
  routers/ui.py     # all routes (async): index, reschedule, done, discard, reschedule-form
  templates/
    index.html          # page shell
    tasks_table.html    # swipeable task cards (rendered by htmx swap)
    time_picker.html    # reschedule modal dialog
src/tests/test.py    # recurrence tests
tasks.json           # input store (source of truth)
tasks2.json          # output written by save_tasks
config.json          # settings (lookahead_days)
```

## Data model (`Task`, src/late/models.py)

Fields: `id` (random 9-bit), `name`, `desc`, `is_active`, `next_occurrence`, `expiry`, `sub_tasks`, `complete_count`, `start`, `interval`, `frequency` (day|week|month|year), `weekdays` (weekly only), `monthly_mode` (monthly only), `end` (count/time).

Semantics:
- `next_occurrence` = when the current occurrence started (start's time-of-day on today's date)
- `expiry` = when it expires (tonight 23:59:00 for daily `interval=1` tasks)
- A task shows in the UI when `next_occurrence < now and is_active`
- `mark_done()` advances the schedule AND increments `complete_count`
- `advance_schedule()` advances the schedule WITHOUT counting (used by discard)
- For `frequency="day"`, `interval==1`: next_occurrence keeps `start`'s time-of-day but advances by day; expiry is that day's 23:59:00. Handled specially in `model_post_init`, `advance_schedule`, and `mark_done`.
- `model_post_init` advances from `start` with a while loop until `expiry >= now`.

## UI / htmx contract

- POST `/{task_id}/reschedule-form` → returns time_picker modal into `#modal-container`
- POST `/{task_id}/reschedule` (form `time` datetime-local, constrained min=now max=expiry) → re-renders table
- POST `/{task_id}/done` → mark done, re-renders table
- POST `/{task_id}/discard` → skip without counting, re-renders table
- Table is re-rendered via `hx-swap="outerHTML"` on `#tasks`.

## JSON persistence

- `load_tasks()` reads `tasks.json`; schedule-level keys (`frequency`, `interval`, etc.) are merged onto each task before `Task.model_validate`.
- `save_tasks()` groups by schedule key, dumps tasks to `tasks2.json`. Currently the `re`-based cleanup/filtering of empty fields is **commented out** until it can be reworked — raw dumps are written as-is.
- `id` collisions possible (`getrandbits(9)`).

## Conventions

- Keep comments minimal; follow existing style.
- Naive datetimes throughout (ruff DTZ warnings are pre-existing and intentionally ignored).
- Run `uv run ruff check src/late/` before finishing edits.