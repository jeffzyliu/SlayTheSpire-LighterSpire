# shellcheck shell=bash
# Shared by verify.sh and bench.sh, which source it: builds the mod, and plays the real game with and without it. A script makes the
# decisions; it comes from https://github.com/jeffzyliu/SlayTheSpire-AppleSilicon. Each game is a copy in work/, without Steam or
# network, and does not touch your saves.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
steam="$HOME/Library/Application Support/Steam/steamapps"
harness=$PWD/work/harness
runs=$harness/work/runs
sets=$PWD/work/sets

die() { echo "FAILED: $*" >&2; exit 1; }

find_mod() {  # NAME.jar
  local found
  found=$(find "$steam/workshop/content/646570" -name "$1" 2> /dev/null | sed -n 1p)
  [ -n "$found" ] || die "$1 is not in the Steam Workshop folder: subscribe to it"
  echo "$found"
}

prepare() {  # GAME.app
  app=$1
  [ -f "$app/Contents/Resources/desktop-1.0.jar" ] || die "not a Slay the Spire app: $app"
  app=$(cd "$app" && pwd)
  local commit=92125ff22ce648ac0d27349ea970b859d9119398 modthespire basemod mod
  if [ "$(git -C "$harness" rev-parse HEAD 2> /dev/null)" != $commit ]; then
    [ -d "$harness/.git" ] || git clone -q https://github.com/jeffzyliu/SlayTheSpire-AppleSilicon.git "$harness"
    git -C "$harness" fetch -q
    git -C "$harness" -c advice.detachedHead=false checkout -q $commit
  fi

  modthespire=$(find_mod ModTheSpire.jar)
  basemod=$(find_mod BaseMod.jar)
  rm -rf work/build "$sets"
  mkdir -p work/build/lib "$sets"/{without,with}/mods
  cp -R pom.xml src work/build/
  cp "$app/Contents/Resources/desktop-1.0.jar" "$modthespire" "$basemod" work/build/lib/
  mvn -B -q -f work/build/pom.xml package || die "the build"

  for set in without with; do
    cp "$modthespire" "$sets/$set/"
    cp "$basemod" "$sets/$set/mods/"
    for mod in ${MODS:+"$MODS"/*.jar}; do cp "$mod" "$sets/$set/mods/"; done
    rm -f "$sets/$set/mods/"{LighterSpire,lighterspire}.jar
  done
  cp work/build/target/LighterSpire.jar "$sets/with/mods/"
}

play() {  # LABEL with|without [JAVA OPTION...]: the result is in $runs/LABEL
  local label=$1 set=$2
  shift 2
  JAVA_TOOL_OPTIONS="$*" STS_MODS=$sets/$set "$harness/tests/run-game.sh" "$app" "$label" > "$sets/$label.log" 2>&1 ||
    { tail -20 "$sets/$label.log" >&2; die "$label; see $runs/$label/game.log"; }
}
same_states() { "$harness/tests/compare-runs.sh" "$runs/$1/out/trace.jsonl" "$runs/$2/out/trace.jsonl"; }  # LABEL LABEL