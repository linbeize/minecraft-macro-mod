#!/bin/sh
# Swaps the mod jar after the game has exited (Linux / macOS). Started by the mod when you click
# "auto update". Arguments: old jar, new jar (.part), final name of the new jar, game pid.
old="$1"; part="$2"; new="$3"; pid="$4"

# Wait for the game to exit (at most ~9 hours).
i=0
while kill -0 "$pid" 2>/dev/null; do
  i=$((i + 1))
  [ "$i" -gt 32000 ] && exit 3   # still running: do nothing
  sleep 1
done

[ -f "$part" ] || [ -f "$new" ] || exit 1
# New jar first, so there is never a moment without the mod.
if [ "$part" != "$new" ] && [ -f "$part" ]; then mv -f -- "$part" "$new" || exit 2; fi
if [ "$old" != "$new" ] && [ -f "$old" ]; then rm -f -- "$old"; fi
exit 0
