#!/usr/bin/env sh
# Builds late.apk with javac + d8 + aapt2 + zipalign + apksigner.
# No cargo, no Gradle, no aapt (v1), no resource files.
set -e

cd "$(dirname "$0")"

PKG=com.hellmakima.late
MIN_API=26
BUILD=build
PLATFORM=${ANDROID_HOME:-$HOME/Android/sdk}/platforms/android-36/android.jar
KEYSTORE=${HOME}/.android/debug.keystore

if [ ! -f "$PLATFORM" ]; then
    echo "missing $PLATFORM" >&2
    exit 1
fi

rm -rf "$BUILD"
mkdir -p "$BUILD/classes" "$BUILD/dex"

# 1. Java -> .class
find src/java -name '*.java' > "$BUILD/sources.txt"
javac -source 8 -target 8 -Xlint:-options \
    -classpath "$PLATFORM" \
    -d "$BUILD/classes" \
    @"$BUILD/sources.txt"

# 2. .class -> classes.dex
d8 --min-api "$MIN_API" --lib "$PLATFORM" \
    --output "$BUILD/dex" \
    $(find "$BUILD/classes" -name '*.class')

# 3. Manifest -> base APK
ASSETS=
if [ -d assets ]; then
    ASSETS="-A assets"
fi

aapt2 link \
    -o "$BUILD/unsigned.apk" \
    --manifest AndroidManifest.xml \
    $ASSETS \
    -I "$PLATFORM"

# 4. Put classes.dex at the APK root
(cd "$BUILD/dex" && jar uf ../unsigned.apk classes.dex)

# 5. Align and sign
zipalign -f 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"

if [ ! -f "$KEYSTORE" ]; then
    mkdir -p "$(dirname "$KEYSTORE")"
    keytool -genkeypair -keystore "$KEYSTORE" \
        -storepass android -keypass android \
        -alias androiddebugkey \
        -dname "CN=Android Debug,O=Android,C=US" \
        -keyalg RSA -keysize 2048 -validity 10000
fi

apksigner sign \
    --ks "$KEYSTORE" \
    --ks-pass pass:android \
    --key-pass pass:android \
    --out "$BUILD/late.apk" \
    "$BUILD/aligned.apk"

echo "built $BUILD/late.apk"

if [ -d /storage/emulated/0/Download ]; then
    cp -f "$BUILD/late.apk" /storage/emulated/0/Download/late.apk
    echo "copied to /storage/emulated/0/Download/late.apk"
fi
