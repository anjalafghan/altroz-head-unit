#!/bin/bash
# Runs every test on the computer, side by side. Run build.sh first.
cd "$(dirname "$0")" || exit 1; T=$(mktemp -d); J="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platforms/android-30/android.jar"
for f in test/*Test.java; do t=$(basename "$f" .java); case $t in RouteTest) echo "$t: skipped, needs a saved route file as its argument"; continue;; PhoneTest) echo "$t: skipped, needs a stand-in for Android's clock"; continue;; esac; (mkdir -p "$T/$t"; javac -encoding UTF-8 -nowarn -cp "$J:build/classes" -d "$T/$t" "$f" 2>&1 | grep error; echo "$t: $(java -cp "$T/$t:build/classes:$J" com.altroz.nowplaying.$t 2>&1 | tail -1)") & done; wait; rm -rf "$T"
