# Late

Minimal tasks and todos manager.

## Two runnable pieces

- **Host CLI** - Rust, from the same `Cargo.toml`.
- **Android app** - Rust core loaded by a small Java activity over JNI.

## Android

Build and install on this phone:

```sh
cargo apk2 build --lib
cp target/debug/apk/late.apk ~/storage/downloads/
termux-open --view --content-type application/vnd.android.package-archive \
  ~/storage/downloads/late.apk
```

Use `--lib` always. Plain `cargo apk2 build` also tries the CLI binary and
panics. If a build was interrupted, `rm -rf target` before rebuilding.

Full architecture, build pipeline, JNI details, commands and gotchas live in
[AGENTS.md](AGENTS.md). Product decisions and the intended file structure are
in [plan.md](plan.md).

## CLI

```sh
cargo run
```

## Tech

Rust: `chrono`, `serde`, `serde_json`, `rand`, `jni`.
Android: Java + XML, built with `cargo-apk2`, aarch64 only, no Gradle.

`src/late/`, `pyproject.toml` and `uv.lock` are the old Python/FastAPI/htmx
implementation. Kept for reference; not used by the CLI or the app.
