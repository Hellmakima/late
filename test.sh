#!/usr/bin/env sh
# Runs the schedule tests on the host JVM. Same org.json jar as ./cli.sh.
set -e

cd "$(dirname "$0")"

JAR=${JSON_JAR:-$HOME/.cache/late/json.jar}
OUT=build/test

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
    src/java/com/hellmakima/late/TaskManager.java \
    src/java/com/hellmakima/late/WidgetLogic.java \
    src/java/com/hellmakima/late/TaskJson.java \
    test/com/hellmakima/late/TaskScheduleTest.java

exec java -classpath "$OUT:$JAR" com.hellmakima.late.TaskScheduleTest
