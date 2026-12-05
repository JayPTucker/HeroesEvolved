#!/bin/sh
# Every strip a power's rework needs, in one background call (the animation skill's fast path).
#
#   sh tools/motion-strips.sh LABEL PREFIX [PREFIX...] [-- extra gradle options]
#
# Shoots every gesture whose name starts with a PREFIX standing into screenshots/LABEL and in first person into
# screenshots/LABEL-first. Extra options after -- go to both runs (say -Plook=crouch, or -Pticks=60 -Pages=...);
# MOTION_ONLY=first or MOTION_ONLY=standing shoots just one of the two. The log is build/motion-strips-LABEL.log and
# its last lines say how each run ended. Run it with `sh`, from anywhere: it moves to the repository itself.
#
#   sh tools/motion-strips.sh sonic-before SONIC_
#   sh tools/motion-strips.sh speed-after SPEED_ WIND_
#   sh tools/motion-strips.sh sonic-long SONIC_GATHER -- -Pticks=60 -Pages=-1,2,5,8,12,16,20,30,45,59.75,63
cd "$(dirname "$0")/.." || exit 1
LABEL=$1; shift
PREFIXES=""
while [ $# -gt 0 ] && [ "$1" != "--" ]; do PREFIXES="$PREFIXES $1"; shift; done
[ "$1" = "--" ] && shift
GESTURES=$(PYTHONIOENCODING=utf-8 py -3 tools/pose-audit.py --names $PREFIXES)
if [ -z "$LABEL" ] || [ -z "$GESTURES" ]; then echo "usage: sh tools/motion-strips.sh LABEL PREFIX [PREFIX...] [-- options]"; exit 2; fi
LOG=build/motion-strips-$LABEL.log
mkdir -p build; : > "$LOG"
echo "gestures: $GESTURES" >> "$LOG"
if [ "$MOTION_ONLY" != "first" ]; then
  ./gradlew runClient --init-script tools/motion-preview.init.gradle -Pgestures=$GESTURES -Plabel=$LABEL "$@" >> "$LOG" 2>&1
  echo "=== standing exit $?" >> "$LOG"
fi
if [ "$MOTION_ONLY" != "standing" ]; then
  ./gradlew runClient --init-script tools/motion-preview.init.gradle -Pgestures=$GESTURES -Plook=first -Plabel=$LABEL-first "$@" >> "$LOG" 2>&1
  echo "=== first exit $?" >> "$LOG"
fi
grep "=== \|MOTION FAIL\|bigger with blending" "$LOG"
