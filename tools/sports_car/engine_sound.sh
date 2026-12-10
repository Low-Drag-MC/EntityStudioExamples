#!/usr/bin/env sh
# Makes the car's engine loop: a hum of a few harmonics of 50 Hz with the firing beat at half that, and a little noise,
# one second long so every part repeats a whole number of times and the loop has no seam. Made rather than recorded, so
# nobody's recording is in the mod. The game turns its pitch with the revs (0.5 to 2, vanilla's limits).
#
#   sh tools/sports_car/engine_sound.sh
set -e
out="$(dirname "$0")/../../src/main/resources/assets/es_examples/sounds/vehicle/engine.ogg"
mkdir -p "$(dirname "$out")"
ffmpeg -y -hide_banner -loglevel error \
  -f lavfi -i "aevalsrc='(0.5*sin(2*PI*50*t)+0.3*sin(2*PI*100*t+1)+0.2*sin(2*PI*150*t+2)+0.12*sin(2*PI*200*t+0.5))*(0.75+0.25*sin(2*PI*25*t))+0.04*(random(0)*2-1)':s=44100:d=1" \
  -af "lowpass=f=1400,volume=0.8" -ac 1 -c:a libvorbis -q:a 4 "$out"
echo "$out"
