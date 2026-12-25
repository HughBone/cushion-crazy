# Cushion Crazy

[Download on Modrinth](https://modrinth.com/mod/cushion-crazy) · Fabric · Minecraft 26.3, 26.4 and 26.4.1

I wanted to put a cushion on top of another cushion. Somehow I ended up giving my couch a working memory.

## How tall is too tall?

![Stacking a rainbow tower of cushions in first person](docs/stack.gif)

Right-click a cushion with another cushion. Repeat until the ceiling becomes a problem.

Four fit in one block. Break the block underneath and the whole stack stays put. Pistons can push and pull them, too, so you can finally build a sofa that leaves when someone tries to sit down.

**Missed the sofa?** Landing on one cushion cuts fall damage by 50%. Two cut it by 75%, three by 90%, and four absorb the lot.

## My pillow just turned the lights on

![A cushion turns pink and a comparator lights a redstone lamp](docs/comparator.gif)

Try this. Put a comparator facing away from a brown cushion and a redstone lamp in front of the comparator. Right-click the cushion with pink dye. Congratulations, your light switch is upholstered.

It works the other way around, too. Give a cushion a strength **5** pulse and it turns red. Cut the power and it stays red. Send **12** and it turns blue. Line up a few hundred and you have a screen with an absolutely terrible thread count.

## One last thing before you go

![A dispenser places a cushion and cycles through dye colors at night](docs/dispenser.gif)

Dispensers can place cushions and dye them. Give a cushion a glow ink sac to make it bright in the dark, or use a brush to undo it when you remember you're trying to sleep.

## Redstone cheat sheet

A comparator reads the top cushion in a stack. Zero power leaves the color alone.

| Strength | Color | Strength | Color | Strength | Color |
| --- | --- | --- | --- | --- | --- |
| 1 | Black | 6 | Orange | 11 | Light blue |
| 2 | Gray | 7 | Yellow | 12 | Blue |
| 3 | Light gray | 8 | Lime | 13 | Purple |
| 4 | White | 9 | Green | 14 | Magenta |
| 5 | Red | 10 | Cyan | 15 | Pink |

Use dye for brown. A brown cushion contributes no comparator signal.

## Installation

- **Minecraft 26.4 or 26.4.1** — use Cushion Crazy **1.0.1**.
- **Minecraft 26.3** — keep Cushion Crazy **1.0.0**.

Use Java 25, Fabric Loader 0.20.1 or later and [Fabric API](https://modrinth.com/mod/fabric-api) for your Minecraft version. Put Fabric API and the Cushion Crazy mod JAR in your `mods` folder. For multiplayer, install both mods on the server and each player's client.

## Building from source

With JDK 25, run `./gradlew build` (Windows users can run `gradlew.bat build`). The playable file is `build/libs/cushions-fixed-1.0.1.jar`. The internal mod ID remains `cushions-fixed` for compatibility. Run `./gradlew runGametest` for the Minecraft server tests.

Released under the [MIT license](LICENSE).
