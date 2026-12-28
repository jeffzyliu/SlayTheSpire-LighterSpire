# Lighter Spire

A ModTheSpire mod for Slay the Spire. The game plays the same, with less work for the processor and the graphics driver. It has three parts, each with its own switch:

- **Fewer Draws**: effects change the blend mode before and after each sprite, and each change ends a draw call. The mod keeps a change waiting until something is drawn with it, so many sprites go into one call. Only changes in the effects of the game itself wait. A mod that calls OpenGL from inside such an effect, for example in a card or a text that the effect shows, can still look wrong.
- **Quiet Wait**: while the game waits for the next frame, it keeps a processor core busy for a millisecond or more. The mod lets it sleep instead. When other programs use all cores, frames can come some milliseconds later than without the mod: then turn this part off. On by default only on macOS, because Java 8 on Windows rounds short sleeps to whole milliseconds.
- **Sound Ahead**: the game decodes a sound when it plays it for the first time, in the middle of a frame. The mod decodes most sounds after the start, on a thread of its own. This takes about 120 MB of memory.

This mod is not released to the steam workshop.

## Installation

This mod requires ModTheSpire, which can be found in the steam workshop. BaseMod is optional, and adds a settings page.

Download the [newest release](https://github.com/jeffzyliu/SlayTheSpire-LighterSpire/releases). Place `LighterSpire.jar` into the `mods` folder next to `desktop-1.0.jar` in the folder of the game. On Mac that is `SlayTheSpire.app/Contents/Resources/mods`. Check the mod checkbox when launching the game with mods, and it is active.

To turn a part on or off, open Mods, Lighter Spire, Config in the main menu. Without BaseMod, edit `LighterSpire/switches.properties` in the preferences folder of ModTheSpire. Anything but `true` or `false` there means the default. A change applies when the game starts again.

## Measured

`./bench.sh` on an M4 Pro at a 60 fps cap, in a 1280x720 window, with BaseMod and an arm64 build of the game ([SlayTheSpire-AppleSilicon](https://github.com/jeffzyliu/SlayTheSpire-AppleSilicon)). A script played three fights. Medians, with the range in brackets. The table is from the first version of Fewer Draws, which let the changes of other mods wait too.

| | without (3 runs) | with (3 runs) |
|---|---|---|
| processor power, W | 0.464 (0.458-0.488) | 0.273 (0.268-0.278) |
| processor use, % of one core | 35 (35-35) | 30 (30-30) |
| loading act 1, ms | 288 (286-300) | 186 (184-193) |
| frames over 20 ms | 5 (3-9) | 5 (4-21) |
| memory at the end, MB | 2483 (2433-2523) | 2540 (2536-2599) |

The number of slow frames did not clearly change. In a fight, `totalRenderCalls` of the game's SpriteBatch went from 541 to 183 per frame, and with 18 other mods from 628 to 207. That is the present version, one run each.

A scripted game went through the same game states with and without the mod.

Not tested: Windows, Linux, running on battery, and frame rates over 60 fps. On the Intel version of the game, the scripted game passed, but nothing was measured. By its design Fewer Draws and Sound Ahead should work there too.

## Building

You need maven and a JDK, 9 or newer. You do not need the game:

```
./get-libs.sh
mvn package
```

`get-libs.sh` downloads the libraries that the game uses into `lib`, and builds stand-ins for the few classes of the game that the mod names. The mod is built into `target/LighterSpire.jar`. Its contents are the same as with the jars of the game.

## Testing

- `./verify.sh` checks that the mod decodes every sound as the game does. Then it plays a scripted game without the mod and with it, once for each ModTheSpire in the Workshop folder. All games must go through the same states, and the log must say that each part works. It takes some minutes, and the window stays hidden.
- `./bench.sh` measures power, loading and slow frames with and without the mod. `MODS=DIR ./bench.sh` does it together with other mods.
- `tests/ci.sh` needs no game, and GitHub runs it for every change. It builds the mod, lets an old ModTheSpire apply it, and applies the patches to the real classes of libGDX and LWJGL. Fewer Draws must draw the same sprites, also next to a mod that calls OpenGL itself, and Quiet Wait must keep the time. It does not check the sounds, because it does not have the decoder of the game.

The first two play the real game in a copy, without Steam and without your saves. They need a Mac with Apple Silicon, ModTheSpire and BaseMod from the steam workshop, and the Command Line Tools.
