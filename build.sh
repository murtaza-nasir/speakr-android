#!/usr/bin/env bash
# Build inside Docker (Android SDK 35, JDK 21). The host needs only Docker.
#   ./build.sh :app:assembleDebug
#   ./build.sh :app:testDebugUnitTest
#   ./build.sh :app:recordRoborazziDebug
#   ./build.sh :app:verifyRoborazziDebug
#
# Uses a Docker volume for the Gradle cache (speakr-gradle by default, override with
# SPEAKR_GRADLE_VOLUME) and coordinates concurrent Docker builds with flock so Gradle cache
# locks never collide.
set -euo pipefail
cd "$(dirname "$0")"

IMAGE=${ANDROID_BUILD_IMAGE:-ghcr.io/cirruslabs/android-sdk:35}
GRADLE_VOL=${SPEAKR_GRADLE_VOLUME:-speakr-gradle}
ANDROID_HOME_VOL=${SPEAKR_ANDROID_HOME_VOLUME:-speakr-android-home}
M2_VOL=${SPEAKR_M2_VOLUME:-speakr-m2}
LOCK=${SPEAKR_ANDROID_LOCK:-/tmp/speakr-android-build.lock}

if [ -z "${SPEAKR_ANDROID_LOCKED:-}" ]; then
  exec 9>>"$LOCK"
  if ! flock -n 9; then
    echo "build.sh: another Android build holds $LOCK; waiting" >&2
    flock 9
  fi
  export SPEAKR_ANDROID_LOCKED=1
fi

DEPLOY_ENV=()
for v in SPEAKR_DEFAULT_SERVER SPEAKR_APP_LINK_HOSTS; do
  if [ -n "${!v:-}" ]; then DEPLOY_ENV+=(-e "$v"); fi
done

KEY_MOUNT=()
if [ -n "${SPEAKR_KEYSTORE_DIR:-}" ]; then
  KEY_MOUNT=(-v "$(cd "$SPEAKR_KEYSTORE_DIR" && pwd)":/keystore:ro -e SPEAKR_KEYSTORE_PROPERTIES=/keystore/keystore.properties)
fi

docker volume create "$GRADLE_VOL" >/dev/null
docker volume create "$ANDROID_HOME_VOL" >/dev/null
docker volume create "$M2_VOL" >/dev/null

exec docker run --rm \
  -v "$PWD":/p \
  -v "$GRADLE_VOL":/gradle \
  -v "$ANDROID_HOME_VOL":/root/.android \
  -v "$M2_VOL":/root/.m2 \
  -e GRADLE_USER_HOME=/gradle \
  -w /p \
  -e HOST_UID="$(id -u)" \
  -e HOST_GID="$(id -g)" \
  ${DEPLOY_ENV[@]+"${DEPLOY_ENV[@]}"} \
  ${KEY_MOUNT[@]+"${KEY_MOUNT[@]}"} \
  "$IMAGE" bash -c './gradlew --console=plain "$@"; rc=$?; chown -R "$HOST_UID:$HOST_GID" /p 2>/dev/null; exit $rc' _ "$@"
