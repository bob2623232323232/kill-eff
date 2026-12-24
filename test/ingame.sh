#!/bin/bash
# Starts the real game in a virtual screen, makes a world and records every kill effect.
mkdir -p run shots
printf '%s\n' onboardAccessibility:false tutorialStep:none pauseOnLostFocus:false guiScale:2 narrator:0 joinedFirstServer:true renderDistance:4 simulationDistance:5 maxFps:60 > run/options.txt
export DISPLAY=:99 LIBGL_ALWAYS_SOFTWARE=1
Xvfb :99 -screen 0 1280x720x24 & sleep 3
env -u CI gradle --no-daemon runClient --args="--width 1280 --height 720" > game.log 2>&1 &
click() { xdotool mousemove "$1" "$2"; sleep 1; xdotool click 1; sleep 3; }
for i in $(seq 90); do grep -q "textures/atlas/gui" game.log && break; sleep 5; done
sleep 25
click 640 296
click 480 688
for i in $(seq 90); do grep -q "KILLFX-DEMO start" game.log && break; sleep 2; done
ffmpeg -y -loglevel error -f x11grab -framerate 30 -video_size 1280x720 -draw_mouse 0 -i :99 -c:v libx264 -preset veryfast -crf 27 -pix_fmt yuv420p shots/demo.mp4 &
REC=$!
for i in $(seq 180); do grep -q "KILLFX-DEMO done" game.log && break; sleep 1; done
sleep 2
import -window root shots/end.png
kill -INT $REC; wait $REC
pkill -f KnotClient || true
