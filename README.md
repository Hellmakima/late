# Late

Minimal tasks and todos manager. Pure Java, no Rust.

## Three runnable pieces

- **Android app** - Java, built into an APK with `javac`, `d8`, `aapt2`,
  `zipalign` and `apksigner`. No Gradle, no cargo, no aapt (v1).
- **Host CLI** - the same task logic on the desktop JVM, for testing and for
  making JSON backups.
- **Schedule tests** - the old Python test suite ported to Java.

## Android

Build and install on this phone:

```sh
./build.sh
cp build/late.apk /storage/emulated/0/Download/late.apk
termux-open --view --content-type application/vnd.android.package-archive \
  /storage/emulated/0/Download/late.apk
```

`build.sh` wipes `build/` and rebuilds from scratch each time. The APK is
signed with `~/.android/debug.keystore`.

## CLI

```sh
./cli.sh list [file]
./cli.sh toggle <index> [file]
./cli.sh add <name> [file]
```

`cli.sh` downloads the `org.json` jar to `~/.cache/late/json.jar` on first
use. The JDK does not ship `org.json`; Android does.

## Tests

```sh
./test.sh
```

Port of the old Python `src/tests/test.py`, plus extra cases: weekly
intervals, month-end overflow, leap years, week-of-month, end counts and
dates, state changes, validation and JSON round trips. Exits non-zero on a
failure.

## Tech

Java 8 source, `java.time` (API 26+), `org.json`, framework widgets only.
Android: `minSdkVersion` 26, `targetSdkVersion` 36, package
`com.hellmakima.late`.

Architecture, build pipeline, JSON format, commands and gotchas live in
[AGENTS.md](AGENTS.md). Product decisions and the intended file structure are
in [plan.md](plan.md).
