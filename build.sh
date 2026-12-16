#!/usr/bin/env sh
# Builds late APK with javac + d8 + aapt2 + zipalign + apksigner.
# Usage: ./build.sh [plain|widget]
set -e

cd "$(dirname "$0")"

FLAVOR=${1:-widget}
case "$FLAVOR" in
    plain)
        MANIFEST=AndroidManifest.plain.xml
        OUT=late-plain.apk
        RES_DIR=
        ;;
    widget)
        MANIFEST=AndroidManifest.widget.xml
        OUT=late-widget.apk
        RES_DIR=res
        ;;
    *)
        echo "usage: ./build.sh [plain|widget]" >&2
        exit 1
        ;;
esac

PKG=com.hellmakima.late
MIN_API=26
BUILD=build/$FLAVOR
PLATFORM=${ANDROID_HOME:-$HOME/Android/sdk}/platforms/android-36/android.jar
KEYSTORE=${HOME}/.android/debug.keystore

if [ ! -f "$PLATFORM" ]; then
    echo "missing $PLATFORM" >&2
    exit 1
fi
if [ ! -f "$MANIFEST" ]; then
    echo "missing $MANIFEST" >&2
    exit 1
fi

rm -rf "$BUILD"
mkdir -p "$BUILD/classes" "$BUILD/dex" "$BUILD/assets" build

# Merge assets: common assets + flavor assets.
if [ -d assets ]; then
    cp -r assets/. "$BUILD/assets/"
fi
if [ "$FLAVOR" = "widget" ] && [ -d assets-widget ]; then
    cp -r assets-widget/. "$BUILD/assets/"
fi

ASSETS=
if [ "$(ls -A "$BUILD/assets" 2>/dev/null)" ]; then
    ASSETS="-A $BUILD/assets"
fi

# 1. Resources (if any): compile -> link to generate R.java + base APK
FLATS=
if [ -d res ]; then
    mkdir -p "$BUILD/gen" "$BUILD/flat"
    aapt2 compile --dir res -o "$BUILD/flat"
    FLATS=$(find "$BUILD/flat" -type f -name '*.flat' | sort)
    aapt2 link \
        -o "$BUILD/unsigned.apk" \
        --manifest "$MANIFEST" \
        --java "$BUILD/gen" \
        $ASSETS \
        -I "$PLATFORM" \
        $FLATS
else
    # no resources: link now (generates empty resources.arsc)
    aapt2 link \
        -o "$BUILD/unsigned.apk" \
        --manifest "$MANIFEST" \
        $ASSETS \
        -I "$PLATFORM"
fi

# 2. Java -> .class (include generated R.java when present)
find src/java -name '*.java' | sort > "$BUILD/sources.txt"
if [ -d "$BUILD/gen" ]; then
    find "$BUILD/gen" -name '*.java' | sort >> "$BUILD/sources.txt"
fi
javac -source 8 -target 8 -Xlint:-options \
    -classpath "$PLATFORM" \
    -d "$BUILD/classes" \
    @"$BUILD/sources.txt"

# 3. .class -> classes.dex
d8 --min-api "$MIN_API" --lib "$PLATFORM" \
    --output "$BUILD/dex" \
    $(find "$BUILD/classes" -name '*.class')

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
    --out "$BUILD/$OUT" \
    "$BUILD/aligned.apk"

echo "built $BUILD/$OUT"

if [ -d /storage/emulated/0/Download ]; then
    cp -f "$BUILD/$OUT" /storage/emulated/0/Download/$OUT
    echo "copied to /storage/emulated/0/Download/$OUT"
fi
