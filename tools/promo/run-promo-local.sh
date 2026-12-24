#!/bin/bash
set -u
REPO=$(cd "$(dirname "$0")/../.." && pwd)
OUT=${PROMO_OUT:-$REPO/promo-out}
PRISM=${PRISM:-$(cygpath -m "$APPDATA")/PrismLauncher}
JAVA25=${JAVA25:-$PRISM/java/java-runtime-epsilon}
JAVA21=${JAVA21:-$PRISM/java/java-runtime-delta}
PACK=${PROMO_PACK:-$PRISM/instances/26.1.2/minecraft/shaderpacks/ComplementaryReimagined_r5.8.1.zip}
LIMIT=${PROMO_TIMEOUT:-1800}
mkdir -p "$OUT"
cd "$REPO" || exit 1
export JAVA_HOME=$JAVA25
export ALSOFT_DRIVERS=null
log="$OUT/run-$(date +%H%M%S).log"
powershell -NoProfile -ExecutionPolicy Bypass -File "$(cygpath -w "$REPO/tools/promo/awake.ps1")" > /dev/null 2>&1 &
awake=$!
start=$(date +%s)
timeout "$LIMIT" ./gradlew :platform-1.21.1:runClientPromo -Pmc=1.21.1 -Ppromo -Pshaders -PshaderPack="$PACK" \
  -PrunJavaHome="$JAVA21" -PgameHeap=3g -PpromoOut="$OUT" "$@" \
  --no-daemon --max-workers=1 "-Dorg.gradle.jvmargs=-Xmx1g" > "$log" 2>&1
code=$?
kill $awake 2>/dev/null
echo "exit=$code $(( $(date +%s) - start ))s log=$log"
grep -h "\[ShatterPromo\]" "$log" | cut -c1-400 | tail -40
