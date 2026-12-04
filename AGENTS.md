# AGENTS.md - late

Read this before touching the code. This file is for humans and agents.

This branch (`java`) is pure Java. There is no Rust, no JNI, no cargo, no
Gradle, no aapt (v1) and no resource files. Three runnable things:

- Host CLI: `./cli.sh ...` -> `cli/com/hellmakima/late/CLI.java`.
- Schedule tests: `./test.sh` -> `test/com/hellmakima/late/TaskScheduleTest.java`.
- Android app: `./build.sh` -> `build/late.apk`.

## 1. What runs on the phone

ART (Android Runtime) runs the app. ART runs DEX, not class files.

- Java -> `javac` -> `.class` -> `d8` -> `classes.dex` -> APK -> ART.

One process, one UI thread. Never block the UI thread with file, network or
long work. `java.time` needs API 26, so `minSdkVersion` is 26.

## 2. What is inside the APK

| Part | Where it comes from |
| --- | --- |
| `AndroidManifest.xml` | `AndroidManifest.xml`, compiled by `aapt2 link` |
| `classes.dex` | `src/java`, via `javac` + `d8` |
| `META-INF/` | Signature from `~/.android/debug.keystore` |

No `res/`, no `.so`. `aapt2 link` still emits an empty 40-byte
`resources.arsc`; that is expected. The UI is built in Java, so there is no
`R` class and no `setContentView(R.layout...)`.

## 3. The build pipeline

`./build.sh` does, in order:

1. `javac -source 8 -target 8` against
   `$ANDROID_HOME/platforms/android-36/android.jar` -> `build/classes`.
2. `d8 --min-api 26 --lib android.jar` -> `build/dex/classes.dex`.
3. `aapt2 link -o unsigned.apk --manifest AndroidManifest.xml -I android.jar`
   -> `build/unsigned.apk`.
4. `jar uf` puts `classes.dex` at the APK root.
5. `zipalign -f 4`, then `apksigner` with the debug keystore.

`build.sh` starts with `rm -rf build`, so every build is clean and takes a few
seconds.

Environment (already exported in `~/.bashrc`):

```sh
ANDROID_HOME=$HOME/Android/sdk
JAVA_HOME=$PREFIX/lib/jvm/java-21-openjdk
```

Tools come from Termux packages: `aapt2`, `d8`, `apksigner`, `zipalign`,
`openjdk-21`. `aapt` (v1) is still installed, but only for `dump` inspection.
Only `aarch64-linux-android` is available here.

## 4. Java sources

- `Task.java` owns the task model, validation and state transitions.
- `Schedule.java` owns the recurrence math as pure functions (no task state).
- `TaskJson.java` owns the JSON format: `to_str` / `from_str`.
- `Frequency.java`, `Week.java`, `MonthlyMode.java`, `End.java` are the small
  model types.
- `Storage.java` reads and writes a task list file.
- `TaskManager.java` is the in-memory list and its state transitions.
- `MainActivity.java` owns the activity, the shared import/export actions and
  the bottom tab bar.
- `TasksScreen.java` renders the task tab.
- `TodoScreen.java` renders the plain todo list; `Todo.java` is its item model
  (`text`, `done`, `created_at`, `planned_date`).
- `TodoJson.java` owns todo persistence in `getFilesDir()/todos.json`.

`Task` fields are package-private so `TaskJson` can persist them; the package
is the module. Keep persistence out of `Task` and schedule math out of both.

`Task.create` has a package-private overload that takes `now`, so tests are
deterministic; the public one uses `ZonedDateTime.now()`. `generate_next_time`
is package-private for the same reason and delegates to `Schedule.next`.

Rules:

- Framework widgets only: `LinearLayout`, `TextView`, `Button`, `ListView`.
  No Compose, no androidx, no Kotlin.
- Java 8 idioms (no records, no `var`), identifiers in `snake_case`.
- `java.time` (`ZonedDateTime`, `DayOfWeek`), not `Calendar`.
- `org.json` (`JSONObject`, `JSONArray`) for persistence. It ships with
  Android, not with the JDK.
- Keep the package `com.hellmakima.late`.

## 5. State, storage, threading

- `TaskManager` keeps tasks in memory. `MainActivity` keeps only view state.
- Tasks persist as JSON in `getFilesDir()/tasks.json`, todos in `todos.json`;
  save on every change, not only in `onDestroy()`.
- `Storage.load_tasks(File)` / `Storage.unload_tasks(File, List<Task>)` do the
  JSON file IO. On Android pass `getFilesDir()`; `Storage` does not hardcode
  a path.
- The task list is the backup format. `TaskJson.to_str` / `TaskJson.from_str`
  produce and parse the same JSON the CLI uses.
- Import/export should use the Storage Access Framework:
  `ACTION_OPEN_DOCUMENT` / `ACTION_CREATE_DOCUMENT`. Java picks the file,
  passes contents through `TaskJson.from_str` / `TaskJson.to_str`. No storage
  permission needed.
- Keep file, network and long work off the UI thread (Java `Thread` +
  `Handler`, or `ExecutorService`).

## 6. JSON format

The on-disk format is the Java schema, not the old Rust/serde one:

```json
{
  "id": 938,
  "name": "Buy milk",
  "desc": null,
  "is_active": true,
  "start": "2026-12-01T05:26:54.386755826Z[GMT]",
  "next_occurrence": "...",
  "expiry": "...",
  "complete_count": 0,
  "scheduled_count": 1,
  "interval": 1,
  "frequency": "day",
  "weekdays": ["MONDAY"],
  "monthly_mode": { "kind": "week", "week": "first" },
  "end": { "kind": "count", "value": 3 }
}
```

`frequency` is lowercase (`day`, `week`, `month`, `year`). `weekdays` uses
`java.time.DayOfWeek` names or `null`. `monthly_mode` and `end` are
`{"kind": ...}` objects or `null`. Timestamps are ISO-8601 with zone via
`ZonedDateTime.toString()`.

`End.count` limits the number of occurrences, not completions. `scheduled_count`
counts occurrences from `start` (1 for the first). When it exceeds `end.count`,
`is_active` becomes false. `End.date` deactivates the task once its next
occurrence is after the date; an occurrence exactly on the date still counts.

Old data is not compatible: `Tasks.json` (capital `"Month"`, `{"Week":"First"}`)
is a Rust/serde dump, and `tasks.json` is the old Python format.

## 7. Host CLI and tests

```sh
./cli.sh list [file]
./cli.sh toggle <index> [file]
./cli.sh add <name> [file]
```

`cli.sh` compiles the model, `Schedule`, `TaskJson`, `Storage.java` and
`CLI.java` into `build/cli`
and runs them on the host JVM. It downloads the `org.json` jar to
`~/.cache/late/json.jar` on first use, because the JDK does not ship it. The
CLI is not part of the APK.

Default file is `Tasks.json` in the current directory.

`./test.sh` runs `TaskScheduleTest`, the Java translation of the old Python
`src/tests/test.py` plus extra coverage. It covers weekly intervals and single
weekdays, monthly fixed-date overflow (31st, 30th, 29th), monthly
week-of-month (first to last), yearly Feb 29 and Dec 31, daily intervals, end
count and end date, complete_count and mark_done state, validation errors, and
JSON round trips. It prints every check and exits non-zero on a failure. It
needs the same org.json jar as the CLI.

## 8. Commands

```sh
# Build the APK
./build.sh

# Run the schedule tests
./test.sh

# Install on this phone
cp build/late.apk /storage/emulated/0/Download/late.apk
termux-open --view --content-type application/vnd.android.package-archive \
  /storage/emulated/0/Download/late.apk

# Inspect
apksigner verify build/late.apk
aapt dump badging build/late.apk
aapt dump xmltree build/late.apk AndroidManifest.xml

# Clean
rm -rf build
```

There is no `adb` here. Build, copy, `termux-open`.

## 9. Gotchas

- `~/storage` does not exist on this phone; use `/storage/emulated/0/...`.
- No `R` class: do not call `findViewById(R.id...)` or reference `R.layout`.
- `aapt2 link` compiles the manifest. `aapt` (v1) is for inspecting APKs only;
  do not use it in `build.sh`.
- If you add resource files, `build.sh` must gain
  `aapt2 compile --dir res -o build/res` and pass the `.flat` files to
  `aapt2 link`, and `MainActivity` must switch to `R`; that is a deliberate
  change.
- `d8 --min-api` must match `minSdkVersion` (currently 26).
- `javac` uses `-classpath android.jar`; do not use `-bootclasspath` on JDK 21.
- The CLI needs the `org.json` jar. The app does not, Android provides it.
- `build/` is gitignored and wiped on every build.

## 10. File map

| File | Owns |
| --- | --- |
| `AndroidManifest.xml` | Package, min/target SDK, activity, launcher |
| `build.sh` | javac + d8 + aapt2 + zipalign + apksigner |
| `cli.sh` | Host JVM runner, fetches the org.json jar |
| `test.sh` | Host JVM runner for the schedule tests |
| `src/java/com/hellmakima/late/Task.java` | Model, validation, state transitions |
| `src/java/com/hellmakima/late/Schedule.java` | Recurrence math |
| `src/java/com/hellmakima/late/TaskJson.java` | JSON format |
| `src/java/com/hellmakima/late/Frequency.java` | Repeat unit |
| `src/java/com/hellmakima/late/Week.java` | Week-of-month position |
| `src/java/com/hellmakima/late/MonthlyMode.java` | Fixed date or week-of-month |
| `src/java/com/hellmakima/late/End.java` | Count or date end |
| `src/java/com/hellmakima/late/Storage.java` | Task-list file IO |
| `src/java/com/hellmakima/late/TaskManager.java` | In-memory state |
| `src/java/com/hellmakima/late/MainActivity.java` | Activity, tabs, import/export |
| `src/java/com/hellmakima/late/TasksScreen.java` | Task tab rows |
| `src/java/com/hellmakima/late/TodoScreen.java` | Todo tab rows and input |
| `src/java/com/hellmakima/late/Todo.java` | One-off todo item |
| `src/java/com/hellmakima/late/TodoJson.java` | Todo JSON format |
| `cli/com/hellmakima/late/CLI.java` | Host CLI commands |
| `test/com/hellmakima/late/TaskScheduleTest.java` | Schedule test cases |
| `plan.md` | Structure and product decisions |
| `build/late.apk` | Build output, ignored |

## 11. Next steps

- Done: `Storage` persists tasks as JSON in `getFilesDir()/tasks.json`.
- Done: SAF import/export (`ACTION_OPEN_DOCUMENT` / `ACTION_CREATE_DOCUMENT`)
  using `TaskJson.from_str` / `TaskJson.to_str`.
- Move the two starter tasks out of `TaskManager` into real task CRUD.
- The homescreen widget needs a `<receiver>` in `AndroidManifest.xml`.
