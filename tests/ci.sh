#!/usr/bin/env bash
# The checks that need neither the game nor a screen. GitHub runs them (.github/workflows/checks.yml).
# Needs maven, a JDK (9 or newer) and shellcheck.
set -euo pipefail
cd "$(dirname "$0")/.."
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

shellcheck ./*.sh tests/*.sh
version=$(sed -n 's/.*"version": "\(.*\)".*/\1/p' src/main/resources/ModTheSpire.json)
grep -q "^    <version>$version</version>" pom.xml || { echo "ModTheSpire.json has version $version, pom.xml another one" >&2; exit 1; }
./get-libs.sh "$work/lib"
cp -R pom.xml src "$work/"
mvn -B -q -f "$work/pom.xml" package
classes="$work/target/classes:$work/lib/*"
javac -nowarn -cp "$classes" -d "$work/tests" tests/*.java 2>&1 | { grep -v -e Unsafe -e '\^' -e warning || true; }

export LOCALAPPDATA=$work XDG_CONFIG_HOME=$work
java=(java -Duser.home="$work" -cp "$work/tests:$classes")
"${java[@]}" -Dlighterspire.fewerDraws=true -Dlighterspire.quietWait=true lighterspire.PatchCheck
"${java[@]}" -Dlighterspire.fewerDraws=true -Dlighterspire.quietWait=true lighterspire.LoaderTest "$work/target/LighterSpire.jar"
diff - <(for system in "Mac OS X" "Windows 11" Linux; do "${java[@]}" lighterspire.DefaultsTest "$system"; done) << END
Mac OS X: fewerDraws on  quietWait on  soundAhead on
Windows 11: fewerDraws on  quietWait off  soundAhead on
Linux: fewerDraws on  quietWait off  soundAhead on
END
echo "OK: the first start has the right parts on"