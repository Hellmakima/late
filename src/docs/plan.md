## Tasks

Tasks are more time oriented todos. they repeat, get skipped. I do not intend to keep a track of when and if a task is completed.
a .josn file. that declares task objects. it also has last completed and notification id.
we pick up objects, if time is still valid and notification is not present, send it
if time is not valid, then we delete notification and make new one and store it
no ty sampling, but we can sandbox it in try catch and make good error messages. or even handle datatyped and throw errors with ValidationError class.

## Todos

there is a very human readable file that is used to store todos.
it marks tasks with timestamp for how long is it due for. ~3 is due in 3 days.
a program stores last updated time and updates the due time.

# cli

cli named td
Helps manage tasks and todos
for now, its all `uv python -c "import td; td.main()"` scripts and a fastapi, jango, htmx interface.

## Techstack

- FastAPI
- Jinja
- htmx
- Tailwindcss
- DaisyUI
- Htmx

All of FE is html, no css files and minimal inline js.
Ignore Styling and CSS for now.

There is no track of task completion history. all data is store in a single JSON file and in live memory.