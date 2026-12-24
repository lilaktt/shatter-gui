#!/bin/bash
{
set -u
windows=
[[ "$(uname -s)" == MINGW* || "$(uname -s)" == MSYS* ]] && windows=1
local_path() { [ -n "$windows" ] && cygpath -m "$1" || echo "$1"; }
platform=$1
set=$2
mode=${3:-functional}
jar=${4:-ours}
shift $(( $# < 4 ? $# : 4 ))
TOOLS=$(cd "$(dirname "$0")" && pwd)
REPO=${COMPAT_REPO:-$(cd "$TOOLS/../.." && pwd)}
ROOT=$(local_path "${COMPAT_ROOT:-$HOME/shatter-ci/compat}")
if [ -n "$windows" ]; then
  PRISM=$(cygpath -m "$APPDATA")/PrismLauncher
  python=(py -3)
  JAVA25=${JAVA25:-$PRISM/java/java-runtime-epsilon}
  JAVA21=${JAVA21:-$PRISM/java/java-runtime-delta}
  JAVA17=${JAVA17:-$PRISM/java/java-runtime-gamma}
  PACK=${COMPAT_PACK:-$PRISM/instances/26.1.2/minecraft/shaderpacks/ComplementaryReimagined_r5.8.1.zip}
  limits=(--max-workers=1 "-Dorg.gradle.jvmargs=-Xmx1g" -PcompatHidden=true "-PgameHeap=${COMPAT_HEAP:-2500m}")
else
  python=(python3)
  JAVA25=${JAVA25:-$HOME/shatter-ci/jdk25}
  JAVA21=${JAVA21:-$HOME/shatter-ci/jdk21}
  JAVA17=${JAVA17:-$HOME/shatter-ci/jdk17}
  PACK=${COMPAT_PACK:-$HOME/shatter-ci/packs/ComplementaryReimagined_r5.8.1.zip}
  limits=(--max-workers=4)
fi
export JAVA_HOME=$JAVA25
export ALSOFT_DRIVERS=null
case $platform in
  fabric-1.20.1) module=platform-1.20.1 key=1.20.1 label=1.20.1-fabric game=$JAVA17 ;;
  fabric-1.21.1) module=platform-1.21.1 key=1.21.1 label=1.21.1-fabric game=$JAVA21 ;;
  neoforge-1.21.1) module=platform-1.21.1-neoforge key=1.21.1-neoforge label=1.21.1-neoforge game=$JAVA21 ;;
  fabric-26.3) module=platform-26.3 key=26.3 label=26.3-fabric game= ;;
  fabric-26.2) module=platform-26.2 key=26.2 label=26.2-fabric game= ;;
  neoforge-26.3) module=platform-26.3-neoforge key=26.3-neoforge label=26.3-neoforge game= ;;
  neoforge-26.2) module=platform-26.2-neoforge key=26.2-neoforge label=26.2-neoforge game= ;;
  neoforge-26.1.2) module=platform-26-neoforge key=26.1-neoforge label=26.1-neoforge game= ;;
  *) echo "unknown platform $platform"; exit 2 ;;
esac
name=${platform}_${set}_${mode}
[ "$jar" = none ] && name=${name}_without
[ -n "${COMPAT_TAG:-}" ] && name=${name}_$COMPAT_TAG
out=$ROOT/results/$name
rm -rf "$out"
mkdir -p "$out"
ours=
[ "$jar" = ours ] && ours=$(ls "${COMPAT_JARS:-$ROOT/jars}"/shatter-gui-*+mc$label.jar)
"${python[@]}" "$TOOLS/select_set.py" --resolved "$ROOT/tools/resolved.json" --cache "$ROOT/cache" --platform "$platform" \
  --set "$set" --jar "$ours" --out "$out/mods.txt" > "$out/set.json" || exit 1
args=("-I" "$TOOLS/init.gradle" ":$module:runCompat" "-Pmc=$key" "-PcompatMods=$out/mods.txt" "-PcompatMode=$mode")
grep -q '/iris-' "$out/mods.txt" && args+=("-PcompatShaderPack=$PACK")
[[ "$platform" == fabric-1.2[01].1 ]] && args+=("-Ploader_version=${COMPAT_LOADER:-0.20.1}")
[ -n "$game" ] && args+=("-PrunJavaHome=$game" "-Porg.gradle.java.installations.paths=$game")
cd "$REPO" || exit 1
start=$(date +%s)
if [ -n "$windows" ]; then
  powershell -NoProfile -ExecutionPolicy Bypass -File "$(cygpath -w "$REPO/tools/promo/awake.ps1")" > /dev/null 2>&1 &
  awake=$!
  trap 'kill $awake 2>/dev/null' EXIT
fi
wrap=()
if [ "$(uname -s)" = Linux ]; then
  export XDG_RUNTIME_DIR=/run/user/$(id -u)
  wrap=(gamescope --backend headless -W 1920 -H 1080 -w 1920 -h 1080 --)
fi
run=$REPO/$module/build/run/compat
rm -rf "$run/compat" "$run/crash-reports"
nice -n "${COMPAT_NICE:-0}" timeout -k 30 "${COMPAT_TIMEOUT:-3600}" "${wrap[@]}" ./gradlew "${args[@]}" "$@" --no-daemon "${limits[@]}" \
  "-Dorg.gradle.daemon.registry.base=$ROOT/registry" > "$out/gradle.log" 2>&1 &
job=$!
(
  limit=$(( $(date +%s) + ${COMPAT_START_LIMIT:-900} ))
  while sleep 10; do
    ls "$run"/crash-reports/*.txt && sleep 20 && kill $job && break
    [ "$(date +%s)" -ge "$limit" ] && [ ! -s "$run/compat/results.jsonl" ] && kill $job && break
  done
) > /dev/null 2>&1 &
dog=$!
wait $job
code=$?
kill $dog 2>/dev/null
cp "$run"/compat/results.jsonl "$out/" 2>/dev/null
cp -r "$run"/compat/shots "$out/" 2>/dev/null
cp "$run"/logs/latest.log "$out/game.log" 2>/dev/null
cp -r "$run"/crash-reports "$out/" 2>/dev/null
echo "$name exit=$code done=$(grep -c '"kind":"done"' "$out/results.jsonl" 2>/dev/null) $(( $(date +%s) - start ))s" | tee -a "$ROOT/results/summary.txt"
exit 0
}
