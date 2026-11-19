
## Project structure

myapp/
|
+-- build.sh
+-- install.sh
+-- clean.sh
|
+-- Cargo.toml
+-- Cargo.lock
|
+-- src/
|   +-- lib.rs
|   |
|   +-- storage.rs
|   +-- import_export.rs
|   +-- logic.rs
|   +-- jni.rs
|
+-- android/
|   |
|   +-- AndroidManifest.xml
|   |
|   +-- java/
|   |   +-- com/example/myapp/
|   |       +-- MainActivity.java
|   |       +-- RustBridge.java
|   |
|   +-- res/
|       |
|       +-- layout/
|       |   +-- activity_main.xml
|       |   +-- page_one.xml
|       |   +-- page_two.xml
|       |
|       +-- drawable/
|       |
|       +-- values/
|           +-- strings.xml
|           +-- colors.xml
|           +-- themes.xml
|
+-- build/
    +-- classes/
    +-- dex/
    +-- resources/
    +-- apk/
    +-- lib/

## Responsibilities

| File                  |  Responsibility                       |
|-----------------------|---------------------------------------|
| MainActivity.java     |  Activity, page navigation, UI events |
| RustBridge.java       |  JNI declarations                     |
| activity_main.xml     |  Main container                       |
| page_one.xml          |  First page                           |
| page_two.xml          |  Second page                          |
| lib.rs                |  Rust module declarations             |
| logic.rs              |  Application logic                    |
| storage.rs            |  Persistent key-value storage         |
| import_export.rs      |  File import/export                   |
| jni.rs                |  Java-Rust interface                  |

## Architecture

             MainActivity
                  |
                  v
              RustBridge
                  |
                  v
              Rust (JNI)
                  |
          +-------+-------+
          |       |       |
        Logic  Storage  Import/
                         Export

## A few decisions

**Storage**: Use Android's native SharedPreferences for persistent key-value storage. Load data into an in-memory representation at startup. Keep application state in memory and persist meaningful changes using asynchronous apply(). Don't rely on saving only when the app exits, since Android can kill the process without calling onDestroy().
**File** import/export: Use Android's Storage Access Framework through Java's ACTION_OPEN_DOCUMENT and ACTION_CREATE_DOCUMENT. No storage permission required. Java handles file selection and passes file contents to Rust through JNI.
**Text box**: Use Android's native EditText.
**Components**: Keep simple components directly in the page XML files.
**Application logic**: Keep application logic in Rust. Java should primarily handle Android-specific functionality, UI interactions and JNI communication.
**Persistence strategy**: Keep data in memory and use SharedPreferences.apply() to asynchronously persist changes.


## Decisions

- Daily Tasks expire at midnigh
- No gui to CRUD tasks
