#!/usr/bin/env bash
# Measure the game with and without the mod, on the same scripted game at a 60 fps cap, and print the medians.
# The window opens behind the others. Leave the Mac alone meanwhile, with the screen on and unlocked: other work changes the numbers.
# Usage: ./bench.sh [ROUNDS, default 3] [GAME.app]     about two minutes for each round
# Environment: MODS=DIR (also load the mods in this folder, in both cases)
# Needs what verify.sh needs, and python3.
source "$(dirname "$0")/tests/game.sh"
prepare "${2:-$steam/common/SlayTheSpire/SlayTheSpire.app}"
rm -rf "$runs"/bench-*
export STS_BENCH=1 STS_FPS=60

for round in $(seq "${1:-3}"); do
  # the other one first every second time, so that none always runs on a warmer Mac
  order='without with'
  [ $((round % 2)) = 1 ] || order='with without'
  for set in $order; do
    play "bench-$set-$round" "$set"
    same_states "bench-without-1" "bench-$set-$round" > /dev/null || die "bench-$set-$round: the game goes another way"
    echo "bench-$set-$round done"
  done
done
python3 -I tests/report.py "$runs"
