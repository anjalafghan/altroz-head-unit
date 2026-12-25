#!/bin/bash
# Fetches the one library the app needs, Google's Conscrypt (Apache 2.0), and checks it is the exact file expected.
set -e; cd "$(dirname "$0")"; mkdir -p lib-conscrypt; cd lib-conscrypt
curl -fsSL -o conscrypt.aar https://repo1.maven.org/maven2/org/conscrypt/conscrypt-android/2.10.0/conscrypt-android-2.10.0.aar
echo "ac0f6c1b6ae6625603b8f68bb1dd5b9120115d97f2428e98679bf97c3e520551  conscrypt.aar" | shasum -a 256 -c -
rm -rf x; unzip -q conscrypt.aar -d x; echo "ready"
