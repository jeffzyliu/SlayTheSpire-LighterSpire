# shellcheck shell=bash
# Shared by verify.sh and bench.sh, which source it: builds the mod, and plays the real game with and without it. A script makes the
# decisions; it comes from https://github.com/jeffzyliu/SlayTheSpire-AppleSilicon. Each game is a copy in work/, without Steam or
# network, and does not touch your saves.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
steam="$HOME/Library/Application Support/Steam/steamapps"
workshop=$steam/workshop/content/646570
harness=$PWD/work/harness
runs=$harness/work/runs
sets=$PWD/work/sets

die() { echo "FAILED: $*" >&2; exit 1; }

workshop_items() {  # NAME.jar: the Workshop items that have it
  local item
  for item in "$workshop"/*/; do [ ! -f "$item/$1" ] || basename "$item"; done
}
modthespires() {  # the Workshop items with ModTheSpire: the official one first, then changed copies, which some players have
  local official=1605060445
  { workshop_items ModTheSpire.jar | grep -x $official; workshop_items ModTheSpire.jar | grep -vx $official; } || true
}
use_modthespire() { cp "$workshop/$1/ModTheSpire.jar" "$2/"; }  # ITEM DIR

prepare() {  # GAME.app
  app=$1
  [ -f "$app/Contents/Resources/desktop-1.0.jar" ] || die "not a Slay the Spire app: $app"
  app=$(cd "$app" && pwd)
  local commit=0ccc94b4e0478b609698055f081c2f09f45e66c4 modthespire basemod mod set
  if [ "$(git -C "$harness" rev-parse HEAD 2> /dev/null)" != $commit ]; then
    [ -d "$harness/.git" ] || git clone -q https://github.com/jeffzyliu/SlayTheSpire-AppleSilicon.git "$harness"
    git -C "$harness" fetch -q
    git -C "$harness" -c advice.detachedHead=false checkout -q $commit
  fi

  modthespire=$(modthespires | sed -n 1p)
  basemod=$(workshop_items BaseMod.jar | sed -n 1p)
  [ -n "$modthespire" ] && [ -n "$basemod" ] || die "ModTheSpire or BaseMod is not in the Steam Workshop folder: subscribe to it"
  rm -rf work/build "$sets"
  mkdir -p work/build/lib "$sets"/{without,with}/mods
  cp -R pom.xml src work/build/
  cp "$app/Contents/Resources/desktop-1.0.jar" "$workshop/$basemod/BaseMod.jar" work/build/lib/
  use_modthespire "$modthespire" work/build/lib
  mvn -B -q -f work/build/pom.xml package || die "the build"

  for set in without with; do
    use_modthespire "$modthespire" "$sets/$set"
    cp work/build/lib/BaseMod.jar "$sets/$set/mods/"
    for mod in ${MODS:+"$MODS"/*.jar}; do cp "$mod" "$sets/$set/mods/"; done
    rm -f "$sets/$set/mods/"{LighterSpire,lighterspire}.jar
  done
  cp work/build/target/LighterSpire.jar "$sets/with/mods/"
}

play() {  # LABEL with|without: the result is in $runs/LABEL
  local label=$1 set=$2
  STS_MODS=$sets/$set "$harness/tests/run-game.sh" "$app" "$label" > "$sets/$label.log" 2>&1 ||
    { tail -20 "$sets/$label.log" >&2; die "$label; see $runs/$label/game.log"; }
}
same_states() { "$harness/tests/compare-runs.sh" "$runs/$1/out/trace.jsonl" "$runs/$2/out/trace.jsonl"; }  # LABEL LABEL
