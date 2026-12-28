#!/usr/bin/env bash
# Play the same scripted game without the mod, with it, and with each of its parts alone. All must go through the same game states.
# Takes some minutes. The game hides its window, so you can go on working.
# Usage: ./verify.sh [GAME.app]     default: the game in the Steam folder
# Needs a Mac with Apple Silicon, the Command Line Tools, maven, a JDK (9 or newer), and ModTheSpire and BaseMod from the Workshop.
source "$(dirname "$0")/tests/game.sh"
prepare "${1:-$steam/common/SlayTheSpire/SlayTheSpire.app}"

check() {  # LABEL FEWER_DRAWS QUIET_WAIT SOUND_AHEAD (each on or off)
  local log=$runs/$1/game.log
  play "$1" with "-Dlighterspire.fewerDraws=$(is_on "$2")" "-Dlighterspire.quietWait=$(is_on "$3")" "-Dlighterspire.soundAhead=$(is_on "$4")"
  grep -qx "lighterspire: fewerDraws $2  quietWait $3  soundAhead $4" "$log" || die "$1: other parts are on: $(grep lighterspire: "$log")"
  if grep -E 'lighterspire: .*(cannot|could not|skipped|is off)' "$log" >&2; then die "$1: the mod reports an error"; fi
  if [ "$4" = on ]; then grep -qE 'lighterspire: [1-9][0-9]* of [0-9]+ sounds' "$log" || die "$1: no sounds decoded ahead"; fi
  same_states verify-without "$1" > "$sets/compared" || die "$1: the game goes another way"
  echo "OK: $1, $(cat "$sets/compared")"
}
is_on() { if [ "$1" = on ]; then echo true; else echo false; fi; }

# all sounds of the game are stereo, those of other mods may be mono
unzip -q work/build/lib/desktop-1.0.jar 'audio/sound/*.ogg' -d work/build
class_path="work/build/tests:work/build/target/classes:work/build/lib/*"
javac -nowarn -cp "$class_path" -d work/build/tests tests/{Changed,SoundTest}.java 2>&1 | { grep -v -e Unsafe -e '\^' -e warning || true; }
java -cp "$class_path" lighterspire.SoundTest tests/mono.ogg work/build/audio/sound/{,*/}*.ogg

play verify-without without
check verify-all on on on
check verify-fewer-draws on off off
check verify-quiet-wait off on off
check verify-sound-ahead off off on
echo "OK: the game plays the same with the mod"