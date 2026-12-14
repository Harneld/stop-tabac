#!/bin/sh
# Fabrique l'APK "Stop Tabac" (Ubuntu : apt install aapt zipalign apksigner dalvik-exchange android-sdk-platform-23 openjdk-21-jdk)
set -e
SRC=$(cd "$(dirname "$0")" && pwd)
OUT=${1:-$SRC/../build}
ANDROID_JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
KEYSTORE=${KEYSTORE:-$SRC/../../cle-signature.jks}
rm -rf "$OUT/tmp"; mkdir -p "$OUT/tmp/gen" "$OUT/tmp/classes" "$OUT/tmp/dex"
aapt package -f -m -J "$OUT/tmp/gen" -M "$SRC/AndroidManifest.xml" -S "$SRC/res" -I "$ANDROID_JAR"
javac --release 8 -nowarn -classpath "$ANDROID_JAR" -d "$OUT/tmp/classes" \
  $(find "$SRC/src" "$OUT/tmp/gen" -name '*.java') 2>&1 | grep -v 'obsolete\|warning' || true
dalvik-exchange --dex --output="$OUT/tmp/dex/classes.dex" "$OUT/tmp/classes"
# La page de l'appli : android/assets/index.html si présent, sinon index.html à la racine du dépôt
mkdir -p "$OUT/tmp/assets"
if [ -f "$SRC/assets/index.html" ]; then cp "$SRC/assets/index.html" "$OUT/tmp/assets/"; else cp "$SRC/../index.html" "$OUT/tmp/assets/"; fi
aapt package -f -M "$SRC/AndroidManifest.xml" -S "$SRC/res" -A "$OUT/tmp/assets" -I "$ANDROID_JAR" -F "$OUT/tmp/unsigned.apk"
(cd "$OUT/tmp/dex" && aapt add "$OUT/tmp/unsigned.apk" classes.dex >/dev/null)
zipalign -f -p 4 "$OUT/tmp/unsigned.apk" "$OUT/tmp/aligned.apk"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -keystore "$KEYSTORE" -storepass stoptabac -keypass stoptabac -alias stoptabac \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Stop Tabac" >/dev/null 2>&1
fi
apksigner sign --ks "$KEYSTORE" --ks-pass pass:stoptabac --key-pass pass:stoptabac --out "$OUT/StopTabac.apk" "$OUT/tmp/aligned.apk"
rm -rf "$OUT/tmp"
echo "APK : $OUT/StopTabac.apk"
