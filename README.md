# late

Simple Android task/todo app (pure Java, Termux build).

## Data

The app has no in-app task creation. Edit `sample-backup.json` and import it from the app.

- `sample-backup.json` includes multiple repeat examples (daily, weekly weekdays, monthly date/week-of-month, yearly, count/date end) plus todos.
- Easy to edit with LLMs: give an LLM `sample-backup.json` and describe the routines you want.
- Backup format: `{"tasks":[...],"todos":[...]}`. Import also accepts a bare task array.

## Build

```bash
./build plain
```
(See `AGENTS.md` for more.)
