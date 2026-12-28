#!/usr/bin/env bash
set -euo pipefail

# PocketJ2ME Build Script
# Requires: JDK 8 (or JDK 11+ with --release 8 / ecj) and CLDC-1.1 / MIDP-2.0 stub JARs
# Place cldcapi11.jar and midpapi20.jar inside ./lib/ before running.

APP_NAME="PocketJ2MEBrowser"
SRC_DIR="src"
BUILD_DIR="build"
CLASSES_DIR="${BUILD_DIR}/classes"
DIST_DIR="dist"
BOOT_CP="lib/cldcapi11.jar:lib/midpapi20.jar"

if [[ ! -f "lib/cldcapi11.jar" || ! -f "lib/midpapi20.jar" ]]; then
  echo "Missing lib/cldcapi11.jar or lib/midpapi20.jar."
  echo "Download them from MicroEmulator / FreeJ2ME / Sun WTK 2.5.2 and place them in ./lib/"
  exit 1
fi

rm -rf "${BUILD_DIR}" "${DIST_DIR}"
mkdir -p "${CLASSES_DIR}" "${DIST_DIR}"

find "${SRC_DIR}" -name "*.java" > "${BUILD_DIR}/sources.txt"

javac -source 1.3 -target 1.3 -bootclasspath "${BOOT_CP}" -d "${CLASSES_DIR}" @"${BUILD_DIR}/sources.txt"

if [[ -d "res" ]]; then
  cp -r res/* "${CLASSES_DIR}/"
fi

jar cfm "${DIST_DIR}/${APP_NAME}.jar" META-INF/MANIFEST.MF -C "${CLASSES_DIR}" .

JAR_SIZE=$(wc -c < "${DIST_DIR}/${APP_NAME}.jar" | tr -d ' ')
cp "PocketJ2MEBrowser.jad" "${DIST_DIR}/${APP_NAME}.jad"
sed -i.bak "s/^MIDlet-Jar-Size:.*/MIDlet-Jar-Size: ${JAR_SIZE}/" "${DIST_DIR}/${APP_NAME}.jad"
rm -f "${DIST_DIR}/${APP_NAME}.jad.bak"

echo "Built ${DIST_DIR}/${APP_NAME}.jar (${JAR_SIZE} bytes) and ${DIST_DIR}/${APP_NAME}.jad"
