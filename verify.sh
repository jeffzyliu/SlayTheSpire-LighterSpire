#!/usr/bin/env bash
# Decode all sounds of the game as the mod does, and as the game does. Then play the same scripted game without the mod and with it,
# once with each ModTheSpire in the Workshop folder. All games must go through the same states, and every part of the mod must work.
# Takes some minutes. The game hides its window, so you can go on working.
# Usage: ./verify.sh [GAME.app]     default: the game in the Steam folder
# Needs a Mac with Apple Silicon, the Command Line Tools, maven, a JDK (9 or newer), and ModTheSpire and BaseMod from the Workshop.
source "$(dirname "$0")/tests/game.sh"
prepare "${1:-$steam/common/SlayTheSpire/SlayTheSpire.app}"

# all sounds of the game are stereo, those of other mods may be mono
unzip -q work/build/lib/desktop-1.0.jar 'audio/sound/*.ogg' -d work/build
class_path="work/build/tests:work/build/target/classes:work/build/lib/*"
javac -nowarn -cp "$class_path" -d work/build/tests tests/{Changed,SoundTest}.java 2>&1 | { grep -v -e Unsafe -e '\^' -e warning || true; }
java -cp "$class_path" lighterspire.SoundTest tests/mono.ogg work/build/audio/sound/{,*/}*.ogg

check() {  # LABEL
  local log=$runs/$1/game.log part
  play "$1" with
  grep -qx 'lighterspire: switches fewerDraws on  quietWait on  soundAhead on' "$log" || die "$1: a part is off"
  for part in fewerDraws quietWait; do grep -qx "lighterspire: $part works" "$log" || die "$1: $part is not in the game"; done
  grep -qE 'lighterspire: [1-9][0-9]* of [0-9]+ sounds' "$log" || die "$1: no sounds decoded ahead"
  if grep -E 'lighterspire: .*(cannot|could not|skipped|is off|neither)' "$log" >&2; then die "$1: the mod reports an error"; fi
  same_states verify-without "$1" > "$sets/compared" || die "$1: the game goes another way"
  echo "OK: $1, $(cat "$sets/compared")"
}

play verify-without without
for item in $(modthespires); do
  use_modthespire "$item" "$sets/with"
  check "verify-with-modthespire-$item"
done
echo "OK: the game plays the same with the mod"
