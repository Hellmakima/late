# Plan

## Project structure

late/
|
+-- build.sh
+-- cli.sh
+-- test.sh
+-- AndroidManifest.xml
|
+-- src/
|   +-- java/
|       +-- com/hellmakima/late/
|           +-- MainActivity.java
|           +-- TasksScreen.java
|           +-- TodoScreen.java
|           +-- Todo.java
|           +-- Frequency.java
|           +-- Week.java
|           +-- MonthlyMode.java
|           +-- End.java
|           +-- Schedule.java
|           +-- Task.java
|           +-- TaskJson.java
|           +-- Storage.java
|           +-- TaskManager.java
|
+-- cli/
|   +-- com/hellmakima/late/
|       +-- CLI.java
|
+-- test/
|   +-- com/hellmakima/late/
|       +-- TaskScheduleTest.java
|
+-- build/
    +-- classes/
    +-- dex/
    +-- cli/
    +-- unsigned.apk
    +-- aligned.apk
    +-- late.apk

## Responsibilities

| File | Responsibility |
| --- | --- |
| MainActivity.java | Activity, tabs, import/export, JSON persistence |
| TasksScreen.java | Task tab rows and toggles |
| TodoScreen.java | Todo tab rows, input and gestures |
| Todo.java | One-off todo item |
| TodoJson.java | Todo JSON format |
| Frequency.java | Repeat unit enum |
| Week.java | Week-of-month position enum |
| MonthlyMode.java | Fixed date or week-of-month |
| End.java | Count or date end |
| Schedule.java | Recurrence math, pure functions |
| Task.java | Task model, validation, state transitions |
| TaskJson.java | JSON format (`to_str` / `from_str`) |
| Storage.java | Task-list file read/write |
| TaskManager.java | In-memory task list |
| CLI.java | Host commands over the same task JSON |
| TaskScheduleTest.java | Schedule test cases ported from Python |
| AndroidManifest.xml | Package, SDK levels, activity, launcher |
| build.sh | javac + d8 + aapt2 + zipalign + apksigner |
| cli.sh | Host JVM runner and org.json jar fetch |
| test.sh | Host JVM test runner |

## Architecture

             MainActivity
                  |
                  v
             TaskManager
                  |
                  v
          Task + Storage (JSON)
                  |
                  v
          Schedule + TaskJson

             CLI (host)
                  |
                  v
          Task + Storage (JSON)
                  |
                  v
          Schedule + TaskJson

No JNI, no Rust, no native library. The app and the CLI share the same Java
classes and the same JSON format.

## A few decisions

**Language**: Pure Java, Java 8 source level, `snake_case` identifiers.
Framework widgets only; no Kotlin, no androidx, no Compose.

**Build**: `javac` -> `d8` -> `aapt2 link` -> `jar uf` -> `zipalign` ->
`apksigner`. No Gradle, no cargo, no aapt (v1). The UI is built in code, so
there are no resource files and no `R` class. `aapt2` still writes an empty
`resources.arsc`.

**Date and time**: `java.time` (`ZonedDateTime`, `DayOfWeek`), which needs
`minSdkVersion` 26.

**JSON**: `org.json`, because Android ships it. The host CLI adds the jar
from Maven. `TaskJson.to_str` / `TaskJson.from_str` are the single source of
truth for the backup format.

**Modules**: `Schedule` holds the recurrence math, `TaskJson` the persistence,
`Task` the state. They share the package; `Task` fields are package-private so
`TaskJson` can read and write them without getter boilerplate.

**Storage**: Keep tasks in memory in `TaskManager`. Persist the JSON task list
with `Storage` in `getFilesDir()/tasks.json`, saving on each change. Do not
wait for `onDestroy()`, since Android can kill the process without calling it.

**File import/export**: Use the Storage Access Framework through
`ACTION_OPEN_DOCUMENT` and `ACTION_CREATE_DOCUMENT`. No storage permission
required. Java picks the file and passes contents through `TaskJson.from_str` /
`TaskJson.to_str`.

**Text box**: Use the framework `EditText`.

**Components**: Keep simple components in code until a resource pipeline
exists.

## Decisions

- Expiry is the next occurrence for every frequency; daily tasks have no special case.
- `End.count` is a limit on occurrences, not completions. `scheduled_count` counts from `start`; when it exceeds the count, `is_active` becomes false.
- `End.date` keeps occurrences up to and including the date, then `is_active` becomes false.
- No GUI to create, edit or delete tasks yet.
- The task JSON file is the backup and import format.
- The CLI is a host-only tool for testing and backups; it is not in the APK.
- Old Rust/serde and Python data files are not migrated.
