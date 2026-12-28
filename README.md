# Lighter Spire

A ModTheSpire mod for Slay the Spire. The game plays the same, with less work for the processor and the graphics driver. It has three parts, each with its own switch:

- **Fewer Draws**: effects change the blend mode before and after each sprite, and each change ends a draw call. The mod keeps a change waiting until something is drawn with it, so many sprites go into one call.
- **Quiet Wait**: while the game waits for the next frame, it keeps a processor core busy for a millisecond or more. The mod lets it sleep instead. On by default only on macOS, because Java 8 on Windows rounds short sleeps to whole milliseconds.
- **Sound Ahead**: the game decodes a sound when it plays it for the first time, in the middle of a frame. The mod decodes most sounds after the start, on a thread of its own. This takes about 120 MB of memory.

This mod is not released to the steam workshop.

## Installation

This mod requires ModTheSpire, which can be found in the steam workshop. BaseMod is optional, and adds a settings page.

Build the mod as described below. Place `LighterSpire.jar` into the `mods` folder next to `desktop-1.0.jar` in the folder of the game. On Mac that is `SlayTheSpire.app/Contents/Resources/mods`. Check the mod checkbox when launching the game with mods, and it is active.

To turn a part on or off, open Mods, Lighter Spire, Config in the main menu. Without BaseMod, edit `LighterSpire/switches.properties` in the preferences folder of ModTheSpire. A change applies when the game starts again.

## Measured

On an M4 Pro at a 60 fps cap, in a 1280x720 window, with 18 other mods and an arm64 build of the game ([SlayTheSpire-AppleSilicon](https://github.com/jeffzyliu/SlayTheSpire-AppleSilicon)). A script played three fights, with a pause of 2 s before each decision. Medians, with the range in brackets. The runs with the mod came after the runs without it, not in alternation.

| | without (5 runs) | with (3 runs) |
|---|---|---|
| processor power, W | 0.454 (0.416-0.469) | 0.306 (0.304-0.307) |
| draw calls per frame | 475 | 210 |
| loading act 1, ms | 335 | 225 |
| frames over 20 ms | 12 (7-17) | 10 (9-12) |
| memory at the end, MB | 2727 | 2847 |

The number of slow frames did not clearly change.

A scripted game went through the same game states with all parts off, with each part alone and with all of them on.

Not tested: Windows, Linux, the Intel version of the game, running on battery, and frame rates over 60 fps. By its design Fewer Draws and Sound Ahead should work there too.

## Building

You need maven and Java 9 or newer. Place these jars into the `lib` directory: `desktop-1.0.jar` from the game, and `ModTheSpire.jar` and `BaseMod.jar` from the steam workshop downloads folder. Then run `mvn package`. The mod is built into `target/LighterSpire.jar`.

`tests/DefaultsTest.java` prints which parts are on at a first start on another system. The top of the file says how to run it.
