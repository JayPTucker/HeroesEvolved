#!/bin/sh
# Pose mistakes found with arithmetic, before any photograph (the animation skill's fast path, step 8).
#
#   sh tools/motion-lint.sh                 every gesture
#   sh tools/motion-lint.sh cryokinesis     one power's gestures (its --strip-list)
#   sh tools/motion-lint.sh CRYO_GROUND     these gestures
#
# Runs the game once with no photographs (-Pset=lint: uitest/MotionLint writes every gesture's numbers to
# build/motion-preview/lint/all.csv, about 2 minutes), then checks them with tools/motion-lint.py, which can be rerun on
# its own in a second after changing a rule. The game's log is build/motion-lint.log.
cd "$(dirname "$0")/.." || exit 1
./gradlew runClient --init-script tools/motion-preview.init.gradle -Pset=lint -Plabel=all > build/motion-lint.log 2>&1
status=$?
grep "MOTION lint\|FAIL" build/motion-lint.log | head -5
if [ $status -ne 0 ]; then echo "the lint run failed (exit $status): see build/motion-lint.log"; exit $status; fi
case "$1" in
  "") exec env PYTHONIOENCODING=utf-8 py -3 tools/motion-lint.py ;;
  *[a-z]*) exec env PYTHONIOENCODING=utf-8 py -3 tools/motion-lint.py --power "$1" ;;
  *) exec env PYTHONIOENCODING=utf-8 py -3 tools/motion-lint.py "$@" ;;
esac
