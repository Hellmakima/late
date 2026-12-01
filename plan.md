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
|           +-- Task.java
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
| MainActivity.java | Activity, UI events, SharedPreferences |
| Task.java | Task model, schedule math, JSON |
| Storage.java | Task-list file read/write |
| TaskManager.java | In-memory task list, done mask |
| CLI.java | Host commands over the same task JSON |
| TaskScheduleTest.java | Schedule test cases ported from Python |
| AndroidManifest.xml | Package, SDK levels, activity, launcher |
| build.sh | javac + d8 + aapt + zipalign + apksigner |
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

             CLI (host)
                  |
                  v
          Task + Storage (JSON)

No JNI, no Rust, no native library. The app and the CLI share the same Java
classes and the same JSON format.

## A few decisions

**Language**: Pure Java, Java 8 source level, `snake_case` identifiers.
Framework widgets only; no Kotlin, no androidx, no Compose.

**Build**: `javac` -> `d8` -> `aapt` (v1) -> `zipalign` -> `apksigner`.
No Gradle, no cargo, no aapt2. The UI is built in code, so there are no
resource files and no `R` class.

**Date and time**: `java.time` (`ZonedDateTime`, `DayOfWeek`), which needs
`minSdkVersion` 26.

**JSON**: `org.json`, because Android ships it. The host CLI adds the jar
from Maven. `Task.to_str` / `Task.from_str` are the single source of truth
for the backup format.

**Storage**: Keep tasks in memory in `TaskManager`. Persist the JSON task list
with `Storage` in `getFilesDir()`. `SharedPreferences` is for small key/value
settings such as the done mask. `apply()` is async; do not rely on saving
only when the app exits, since Android can kill the process without calling
`onDestroy()`.

**File import/export**: Use the Storage Access Framework through
`ACTION_OPEN_DOCUMENT` and `ACTION_CREATE_DOCUMENT`. No storage permission
required. Java picks the file and passes contents through `Task.from_str` /
`Task.to_str`.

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
