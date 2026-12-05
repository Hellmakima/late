#!/usr/bin/env sh
# Runs the host CLI. Needs the org.json jar because the JDK does not ship it.
set -e

cd "$(dirname "$0")"

JAR=${JSON_JAR:-$HOME/.cache/late/json.jar}
OUT=build/cli

if [ ! -f "$JAR" ]; then
    mkdir -p "$(dirname "$JAR")"
    echo "downloading org.json -> $JAR" >&2
    curl -fsSL -o "$JAR" \
        https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar
fi

mkdir -p "$OUT"
javac -source 8 -target 8 -Xlint:-options -classpath "$JAR" -d "$OUT" \
    src/java/com/hellmakima/late/Frequency.java \
    src/java/com/hellmakima/late/Week.java \
    src/java/com/hellmakima/late/MonthlyMode.java \
    src/java/com/hellmakima/late/End.java \
    src/java/com/hellmakima/late/Schedule.java \
    src/java/com/hellmakima/late/Task.java \
    src/java/com/hellmakima/late/TaskJson.java \
    src/java/com/hellmakima/late/Todo.java \
    src/java/com/hellmakima/late/TodoJson.java \
    src/java/com/hellmakima/late/Storage.java \
    cli/com/hellmakima/late/CLI.java

exec java -classpath "$OUT:$JAR" com.hellmakima.late.CLI "$@"
