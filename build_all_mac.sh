#!/bin/bash

set -euo pipefail

cd "$(dirname "$0")"
VERSION="$(sed -n 's/^mod_version=//p' gradle.properties | tr -d '\r')"
if [ -z "$VERSION" ]; then
  echo "ERROR: mod_version is missing from gradle.properties"
  exit 1
fi
JAVASSIST="libs/javassist-3.30.2-GA.jar"
MERGER_SRC="scripts/UniversalJarMerger.java"
MERGER_OUT="$(mktemp -d "${TMPDIR:-/tmp}/vividmove-merger.XXXXXX")"
trap 'rm -rf "$MERGER_OUT"' EXIT

MCS=("1.21.1" "1.21.11" "26.2" "26.3" "26.4")
LOADERS=("fabric" "neoforge")

mkdir -p releases

chmod +x ./gradlew

echo "=== Clean ==="
./gradlew clean "$@"

echo "=== Build Fabric + NeoForge ==="

for mc in "${MCS[@]}"; do
  for loader in "${LOADERS[@]}"; do

    echo
    echo "Building MC $mc / $loader"

    ./gradlew build \
      -Ptarget_mc="$mc" \
      -Ptarget_loader="$loader" "$@"

    SRC="build/${loader}-mc${mc}/libs/vivid_move-${VERSION}+${loader}-mc${mc}.jar"
    DST="releases/vivid_move-${VERSION}+${loader}-mc${mc}.jar"

    if [ ! -f "$SRC" ]; then
      echo "ERROR: missing build output:"
      echo "$SRC"
      exit 1
    fi

    cp "$SRC" "$DST"

  done
done

echo
echo "=== Compile UniversalJarMerger ==="

javac \
  -cp "$JAVASSIST" \
  -d "$MERGER_OUT" \
  "$MERGER_SRC"

echo
echo "=== Build Universal JARs ==="

for mc in "${MCS[@]}"; do

  java \
    -cp "$MERGER_OUT:$JAVASSIST" \
    UniversalJarMerger \
    "releases/vivid_move-${VERSION}+fabric-mc${mc}.jar" \
    "releases/vivid_move-${VERSION}+neoforge-mc${mc}.jar" \
    "releases/vivid_move-${VERSION}+universal-mc${mc}.jar"

done

echo
echo "=== Done ==="
ls -lh releases/"vivid_move-${VERSION}"*.jar
