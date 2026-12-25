#!/bin/bash
# Builds build/altroz-link.apk with the Android SDK tools only. No Gradle, no libraries.
set -e; cd "$(dirname "$0")"
S="${ANDROID_HOME:-$HOME/Library/Android/sdk}"; T="$S/build-tools/33.0.2"; D8="$S/build-tools/30.0.3/d8"; J="$S/platforms/android-30/android.jar"
K="$HOME/.android/debug.keystore"; [ -f "$K" ] || { mkdir -p "$HOME/.android"; keytool -genkeypair -keystore "$K" -storepass android -keypass android -alias androiddebugkey -dname "CN=Android Debug,O=Android,C=US" -keyalg RSA -validity 10000; }
rm -rf build; mkdir -p build/classes build/dex
"$T/aapt2" compile --dir res -o build/res.zip
"$T/aapt2" link -o build/base.apk -I "$J" --manifest AndroidManifest.xml build/res.zip
javac -nowarn -source 8 -target 8 -bootclasspath "$J:$S/build-tools/30.0.3/core-lambda-stubs.jar" -d build/classes src/com/altroz/link/*.java
"$D8" --release --min-api 26 --lib "$J" --output build/dex build/classes/com/altroz/link/*.class
(cd build/dex && zip -q ../base.apk classes.dex)
"$T/zipalign" -f 4 build/base.apk build/aligned.apk
"$T/apksigner" sign --ks "$K" --ks-pass pass:android --out build/altroz-link.apk build/aligned.apk
"$T/apksigner" verify build/altroz-link.apk && ls -l build/altroz-link.apk
