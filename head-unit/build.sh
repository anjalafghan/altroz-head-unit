#!/bin/bash
# Builds build/nowplaying.apk with the Android SDK tools only. No Gradle. One library: Google's Conscrypt, for the route service's TLS 1.3. ARM64=1 also adds the library for 64-bit devices and the Android emulator.
set -e; cd "$(dirname "$0")"
S="${ANDROID_HOME:-$HOME/Library/Android/sdk}"; T="$S/build-tools/33.0.2"; D8="$S/build-tools/30.0.3/d8"; J="$S/platforms/android-30/android.jar"
K="$HOME/.android/debug.keystore"; [ -f "$K" ] || { mkdir -p "$HOME/.android"; keytool -genkeypair -keystore "$K" -storepass android -keypass android -alias androiddebugkey -dname "CN=Android Debug,O=Android,C=US" -keyalg RSA -validity 10000; }
[ -d lib-conscrypt/x ] || ./get-conscrypt.sh
rm -rf build; mkdir -p build/classes build/dex
"$T/aapt2" compile --dir res -o build/res.zip
"$T/aapt2" link -o build/base.apk -I "$J" --manifest AndroidManifest.xml -A assets -0 webp -0 jpg build/res.zip
javac -nowarn -source 8 -target 8 -bootclasspath "$J:$S/build-tools/30.0.3/core-lambda-stubs.jar" -cp lib-conscrypt/x/classes.jar -d build/classes src/com/altroz/nowplaying/*.java
"$D8" --release --min-api 26 --lib "$J" --output build/dex build/classes/com/altroz/nowplaying/*.class lib-conscrypt/x/classes.jar
(cd build/dex && zip -q ../base.apk classes.dex)
for a in armeabi-v7a ${ARM64:+arm64-v8a}; do mkdir -p build/lib/$a; cp lib-conscrypt/x/jni/$a/libconscrypt_jni.so build/lib/$a/; done; (cd build && zip -qr base.apk lib)
"$T/zipalign" -f 4 build/base.apk build/aligned.apk
"$T/apksigner" sign --ks "$K" --ks-pass pass:android --out build/nowplaying.apk build/aligned.apk
"$T/apksigner" verify build/nowplaying.apk && ls -l build/nowplaying.apk
