# Plan

## Project structure

 late
├──  AGENTS.md
├── 󰗀 AndroidManifest.plain.xml
├── 󰗀 AndroidManifest.widget.xml
├──  assets
│   └──  fonts
│       ├──  JetBrainsMonoNerdFont-Regular.ttf
│       └──  OFL-JetBrainsMono.txt
├──  assets-widget
│   └──  mascot.png
├──  build
│   ├──  plain
│   └──  widget
├──  build.sh
├──  cli
│   └──  com
│       └──  hellmakima
│           └──  late
│               └──  CLI.java
├──  cli.sh
├──  plan.md
├── 󰂺 README.md
├──  res
│   ├──  layout
│   │   └── 󰗀 mascot_widget.xml
│   └──  xml
│       └── 󰗀 mascot_widget_info.xml
├──  sample-backup.json
├── 󰣞 src
│   └──  java
│       └──  com
│           └──  hellmakima
│               └──  late
│                   ├──  BackupJson.java
│                   ├──  End.java
│                   ├──  Fonts.java
│                   ├──  Frequency.java
│                   ├──  MainActivity.java
│                   ├──  MascotWidgetProvider.java
│                   ├──  MonthlyMode.java
│                   ├──  Schedule.java
│                   ├──  Storage.java
│                   ├──  Task.java
│                   ├──  TaskJson.java
│                   ├──  TaskManager.java
│                   ├──  TasksScreen.java
│                   ├──  Todo.java
│                   ├──  TodoJson.java
│                   ├──  TodoScreen.java
│                   ├──  Week.java
│                   └──  WidgetLogic.java
├──  test
│   └──  com
│       └──  hellmakima
│           └──  late
│               └──  TaskScheduleTest.java
└──  test.sh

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

## Mascot schedule

```python
count = get_pending_task_count()
season = get_season() # summer, winter, monsoon, fall, spring.
weekend = is_weekend() # Saturday, Sunday
0000 - 0400 or 2230 - 2300: 'curled up under blanket', 'pillow hug', 'bedside_view_facing_towards','bedside_view_facing_away', 'asleep_closeup') # (3 images)
0400 - 0600: 'early_ibadah' # reading dim light / moon light. quran, salah, tasbeeh, (3 images)
0600 - 0700: 'morning_activities' # walk in park, cycling, cooking breakfast, reading, opening curtains, watching sunrise, sitting by window, feeding birds, watering plants
0700 - 0800: 'morning_activities2' # watching sunrise, sitting by window, feeding birds, watering plants
0800 - 0830: 'breakfast' # eating breakfast (chai, eggs, toast, sandwich, coffee), feeding breakfast POV
0830 - 0900: 'getting_ready', 'foggy_bathroom_glass', 'lipstick_closeup', 'braiding_hair', 'picking_dress_in_bath-robe') # etc (6-7 images)
0830 - 1000: 'reading, being productive'
1200 - 1300: 'working_at_desk', 'planning_day', 'drinking_coffee', 'checking_tasks')
1300 - 1330: 'having_lunch', 'reading', 'working', 'taking_a_break')
1700 - 1715: 'eating biscuits', 'reading mange'
1715 -


images = get_image_desc()
set_image(random.choice([image for image in images])

```
Raining - Watching rain through window, holding warm mug, sitting wrapped in blanket
Hot weather - Tying hair up, drinking cold water, using handheld fan
Cold weather - Wearing oversized sweater, warming hands around mug, wrapped in blanket
Weekend - Sleeping in, baking, shopping, movie night, lazy breakfast
randomly on free time - bunny outfit, shopping, relaxing in bathtub,
Different outfits, hairstyles, accessories.


## Todos

- Write tests for widget scheduling algorithm.
- Widget assets and logic
- multiple `desc` to pick one at random.

## CLI interface for app (Not implemented)
The main alternative you're missing is Android ContentProvider — expose selected data from your app's private/shared storage through content URIs, allowing other apps to read or write without exposing the storage itself. Another option is a bound Service (AIDL), which allows direct inter-app communication through IPC rather than file sharing.

- ContentProvider is probably your best fit for data access.
- Bound Service + Messenger is simpler than AIDL for command/request-response communication.
- BroadcastReceiver + Intent is another lightweight option for sending small messages/events, though not ideal for bulk data.
with this I intend to
- get current tasks
- allow an agent to read/edit/update/delete tasks
- get current todos
- add new todos
all with CLI
