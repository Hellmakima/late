# Late

Minimal tasks and todos manager. Pure Java, no Rust.

## Two runnable pieces

- **Android app** - Java, built into an APK with `javac`, `d8`, `aapt` (v1),
  `zipalign` and `apksigner`. No Gradle, no cargo, no aapt2.
- **Host CLI** - the same task logic on the desktop JVM, for testing and for
  making JSON backups.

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

## Tech

Java 8 source, `java.time` (API 26+), `org.json`, framework widgets only.
Android: `minSdkVersion` 26, `targetSdkVersion` 36, package
`com.hellmakima.late`.

Architecture, build pipeline, JSON format, commands and gotchas live in
[AGENTS.md](AGENTS.md). Product decisions and the intended file structure are
in [plan.md](plan.md).
