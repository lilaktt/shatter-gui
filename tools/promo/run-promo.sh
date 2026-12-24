#!/bin/bash
set -u
REPO=$(cd "$(dirname "$0")/../.." && pwd)
OUT=${PROMO_OUT:-$REPO/promo-out}
JAVA25=${JAVA25:-$HOME/shatter-ci/jdk25}
JAVA21=${JAVA21:-$HOME/shatter-ci/jdk21}
PACK=${PROMO_PACK:-$HOME/framesmith-ci/src/run-selftest/shaderpacks/ComplementaryReimagined_r5.8.1.zip}
REG=${PROMO_REGISTRY:-$HOME/shatter-ci/reg-promo}
LIMIT=${PROMO_TIMEOUT:-1800}
mkdir -p "$OUT"
cd "$REPO" || exit 1
export JAVA_HOME=$JAVA25
export ALSOFT_DRIVERS=null
export XDG_RUNTIME_DIR=/run/user/$(id -u)
log="$OUT/run-$(date +%H%M%S).log"
start=$(date +%s)
timeout "$LIMIT" gamescope --backend headless -W 1080 -H 1920 -w 1080 -h 1920 -- \
  ./gradlew :platform-1.21.1:runClientPromo -Pmc=1.21.1 -Ppromo -Pshaders -PshaderPack="$PACK" \
  -PrunJavaHome="$JAVA21" -PgameHeap=4g -PpromoOut="$OUT" "$@" \
  --no-daemon -Dorg.gradle.daemon.registry.base="$REG" > "$log" 2>&1
code=$?
./gradlew --stop -q -Dorg.gradle.daemon.registry.base="$REG" > /dev/null 2>&1
echo "exit=$code $(( $(date +%s) - start ))s log=$log"
grep -h "\[ShatterPromo\]" "$log" | tail -40
