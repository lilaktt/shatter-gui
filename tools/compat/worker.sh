#!/bin/bash
ROOT=${COMPAT_ROOT:-$HOME/shatter-ci/compat}
TOOLS=$(cd "$(dirname "$0")" && pwd)
touch "$ROOT/queue.txt"
while [ ! -e "$ROOT/stop" ]; do
  if [ -e "$ROOT/pause" ] || [ ! -s "$ROOT/queue.txt" ]; then
    rm -f "$ROOT/busy"
    sleep 5
    continue
  fi
  line=$(head -n 1 "$ROOT/queue.txt")
  sed -i 1d "$ROOT/queue.txt"
  echo "$line" > "$ROOT/busy"
  bash "$TOOLS/run.sh" $line
done
rm -f "$ROOT/busy" "$ROOT/stop"
