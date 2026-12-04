#!/bin/sh
# Every unfinished power's "before" strips in one background call, so a rework starts with its photographs already
# taken (the animation skill's fast path, step 1). Shoot them from a clean, committed checkout.
#
#   sh tools/motion-befores.sh                     every power below
#   sh tools/motion-befores.sh pyro:pyrokinesis    just these (LABEL:POWER, the label is the power's package)
#
# Each power goes to screenshots/LABEL-before and LABEL-before-first, with its log at
# build/motion-strips-LABEL-before.log (as tools/motion-strips.sh). One summary line per power goes to
# build/motion-befores.log; the last line is "=== befores done".
# Remove a power from the list below once its rework is finished.
cd "$(dirname "$0")/.." || exit 1
LIST="$*"
[ -z "$LIST" ] && LIST="electro:electrokinesis mimicry:mimicry phasing:geokinesis hydro:hydrokinesis
  radiation:induced_radioactivity invisibility:invisibility amplify:power_amplification pyro:pyrokinesis
  shapeshift:shapeshifting time:space-time telepathy:telepathy vibe:vibe assembly:matter_assembly"
: > build/motion-befores.log
for pair in $LIST; do
  label=${pair%%:*}; power=$(echo "${pair#*:}" | tr _ ' ')
  gestures=$(PYTHONIOENCODING=utf-8 py -3 tools/pose-audit.py --strip-list "$power")
  if [ -z "$gestures" ]; then echo "$label: no gestures for '$power'" >> build/motion-befores.log; continue; fi
  sh tools/motion-strips.sh "$label-before" $gestures > /dev/null 2>&1
  echo "$label: $(grep -c '=== .* exit 0' "build/motion-strips-$label-before.log")/2 runs passed" >> build/motion-befores.log
done
echo "=== befores done" >> build/motion-befores.log
cat build/motion-befores.log
