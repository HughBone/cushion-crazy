# Cushion Crazy

Turn a row of Minecraft cushions into a redstone display. Send a strength 5 pulse to a cushion and it turns red. Cut the power and it stays red. Send strength 12 and it switches to blue. A comparator can read the color back, even after the pulse ends.

## Installation

Use Minecraft Java Edition **26.3**, Java 25, Fabric Loader 0.20.1 or later and [Fabric API](https://modrinth.com/mod/fabric-api) for 26.3. Put Fabric API and the Cushion Crazy mod JAR in your `mods` folder. For multiplayer, install both mods on the server and each player's client.

## Building with cushions

- Place cushions directly on top of one another. Four fit in one block. Remove the support to leave them floating, or use pistons to move them.
- Right-click a placed cushion with dye to recolor it. Dispensers can place and dye cushions too.
- Use a glow ink sac to keep a cushion bright in the dark. Use a brush to remove the effect.
- Land on one, two or three stacked cushions to reduce fall damage by 50%, 75% or 90%. Four cushions absorb all fall damage.

## Redstone colors

Power the cushion with a new signal strength to change its color. A signal of zero leaves the last color in place. A comparator reads the top cushion in a stack.

| Strength | Color | Strength | Color | Strength | Color |
| --- | --- | --- | --- | --- | --- |
| 1 | Black | 6 | Orange | 11 | Light blue |
| 2 | Gray | 7 | Yellow | 12 | Blue |
| 3 | Light gray | 8 | Lime | 13 | Purple |
| 4 | White | 9 | Green | 14 | Magenta |
| 5 | Red | 10 | Cyan | 15 | Pink |

Use dye for brown. A brown cushion contributes no comparator signal.

## Building from source

With JDK 25, run `./gradlew build` (Windows users can run `gradlew.bat build`). The playable file is `build/libs/cushions-fixed-1.0.0.jar`. The internal mod ID remains `cushions-fixed` for compatibility. Run `./gradlew runGametest` for the Minecraft server tests.

Released under the [MIT license](LICENSE).
