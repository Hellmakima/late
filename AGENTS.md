# AGENTS.md - late

Pure Java Android app (no Rust/JNI/Gradle/res). Runs on Termux (aarch64).

## Commands

```sh
./build.sh                                      # build -> build/late.apk + copy to Downloads
./test.sh                                       # schedule tests
./cli.sh list [file]                            # host CLI (default Tasks.json)
./cli.sh toggle <index> [file]
./cli.sh add <name> [file]
```

Install (no adb): copy apk to `/storage/emulated/0/Download/` and `termux-open`.

## Environment

- `ANDROID_HOME=$HOME/Android/sdk`, `JAVA_HOME=$PREFIX/lib/jvm/java-21-openjdk` (set in `~/.bashrc`).
- Tools: `aapt2`, `d8`, `apksigner`, `zipalign`, `openjdk-21` (Termux). `aapt` v1 is for inspection only.
- CLI/tests fetch `org.json` jar to `~/.cache/late/json.jar` on first use (JDK doesn't ship it; Android does).

## Constraints / gotchas

- No `res/`, no `R`, no `setContentView(R.layout...)`. UI is built in Java. If you add resources, update `build.sh` for `aapt2 compile` + pass `.flat` to link, and switch to `R`.
- `aapt2 link` emits an empty 40-byte `resources.arsc`; expected.
- `d8 --min-api` must match `minSdkVersion` (26, needed for `java.time`).
- `javac` uses `-classpath android.jar` (not `-bootclasspath` on JDK 21).
- `~/storage` does not exist here; use `/storage/emulated/0/...`.
- `build/` is gitignored and wiped on every build.
- Keep file/network/long work off the UI thread.
- Save state on every change, not only `onDestroy()`.
- Make frequent commits after every change.
- Framework widgets only, Java 8 idioms, `snake_case`, `java.time`, `org.json`, package `com.hellmakima.late`.

## Font

`assets/fonts/JetBrainsMonoNerdFont-Regular.ttf` is subsetted (small). To add glyphs, re-subset from the original full font (or a git copy) with the full needed set:

```sh
pyftsubset <full-font.ttf> --output-file=assets/fonts/JetBrainsMonoNerdFont-Regular.ttf --unicodes="U+0020-007E,U+2190-2193,U+276F" --layout-features='kern,liga,calt'
```

Current set: basic Latin + `←↑↓→` + `❯`. Keep baseline, append codepoints as needed.

## Data notes

- Old data not compatible: `Tasks.json` is old Rust/serde format; `tasks.json` is old Python format.
- Backup import accepts combined `{"tasks":[...],"todos":[...]}` or a bare task array (old format).

