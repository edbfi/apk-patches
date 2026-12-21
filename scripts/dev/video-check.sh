#!/usr/bin/env bash
# SPDX-License-Identifier: AGPL-3.0-or-later
# Play a moving test clip on ANDROID_SERIAL. Passes when its picture moves and SurfaceFlinger survives.
set -euo pipefail

serial=${ANDROID_SERIAL:?Set ANDROID_SERIAL}
root=$(mktemp -d)
clip=/sdcard/Movies/edbfi-video-check.mp4
trap 'adb -s "$serial" shell "input keyevent BACK; rm -f $clip" >/dev/null 2>&1 || true; rm -rf "$root"' EXIT

on() { adb -s "$serial" shell "$@" | tr -d '\r'; }

# The middle of the screen, without the clock or the player's controls.
frame() {
    adb -s "$serial" exec-out screencap -p > "$root/$1.png"
    ffmpeg -loglevel error -y -i "$root/$1.png" -vf crop=iw:ih/5 -f rawvideo -pix_fmt rgb24 "$root/$1.rgb"
}

# 720 pixels wide: not a multiple of 512, so an unfixed GPU driver rejects it.
ffmpeg -loglevel error -y -f lavfi -i testsrc2=size=720x1280:rate=30:duration=20 -c:v libx264 -preset ultrafast \
    -pix_fmt yuv420p "$root/clip.mp4"
adb -s "$serial" push "$root/clip.mp4" "$clip" >/dev/null
on settings put secure immersive_mode_confirmations confirmed
before=$(on pidof surfaceflinger)
on am start -W -a android.intent.action.VIEW -t video/mp4 -d "file://$clip" \
    -n com.android.gallery3d/.app.MovieActivity >/dev/null
sleep 4
frame first
sleep 2
frame second
after=$(on pidof surfaceflinger)
[[ -n $before && $before == "$after" ]] || { echo "SurfaceFlinger restarted during playback." >&2; exit 1; }
if cmp -s "$root/first.rgb" "$root/second.rgb"; then echo "The video's picture doesn't move." >&2; exit 1; fi
echo "Video plays on $serial."
