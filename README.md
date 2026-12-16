# BlockSpeedRun Timer

A Fabric mod for **Minecraft 1.16.5** that times item speedruns for [BlockSpeedRun](https://blockspeedrun.com). This branch is the 1.16.5 version; the one for current Minecraft is on `main`, and both work the same way.

1. On the title screen, click **BlockSpeedRun** (or press **B** in game) and pick any block or item.
2. Create a new world. The timer waits at 0.000 and starts the moment you first move, look around or press a key in the world.
3. The moment the item lands in your inventory (or on your cursor, e.g. straight out of a crafting table), the timer stops, plays a sound and posts your times in chat with a **[Submit on BlockSpeedRun]** link.

The mod never uploads anything. Submitting a run is still up to you, on the website.

## The timer

Shown in the top-right corner (it moves below any toasts so they never cover it).

Both clocks start together on your **first input** in the new world: a movement, jump, sneak or sprint key, attacking or using, opening the inventory, dropping or swapping an item, picking a hotbar slot, scrolling the hotbar, or turning the camera. Until then the timer shows 0.000 and *Starts when you move*, however long the world takes to load. Chat, the player list, F3, screenshots and the pause menu don't start it.

| | Stops counting |
| --- | --- |
| **RTA** (real time) | Never, until you get the item |
| **IGT** (in-game time) | While the game is paused (pause menu, or an unfocused window with pause-on-lost-focus) |

Only a **new** world starts the timer: rejoining an old singleplayer world doesn't. On a server, joining a world younger than 30 seconds starts it. If you already have the item when you join, it doesn't start. Leaving the world mid-run abandons it. A **Restart timer** key (unbound by default, see Controls > Key Binds > BlockSpeedRun) resets the run on the spot; it starts again on your next input.

## Leaderboards in game

The picker shows, for the selected item and seed type (Random Seed / Set Seed):

- the world record time and holder, next to the item,
- the full leaderboard, fastest first (click a run to open it on the website),
- **Newest runs** for that item, and **Recent (all items)**: the latest runs submitted anywhere on the site (click one to jump to its item).

Items with a world record get a gold dot in the grid. The filter button narrows the grid to items on the site or with a world record. Double-click an item to make it your target straight away.

All of it comes from the website's read-only API (`/api/v1/items`, `/api/v1/leaderboard`, `/api/v1/recent`), cached for a minute.

## Settings

`config/blockspeedrun.json`:

| Key | Default | |
| --- | --- | --- |
| `targetItem` | `""` | The item you race for, e.g. `minecraft:clay_ball` (set from the picker) |
| `seedType` | `"random"` | `random` or `set`: which board you see |
| `apiBaseUrl` | `"https://blockspeedrun.com"` | The BlockSpeedRun site to read from, e.g. `http://localhost:3000` while developing the site |
| `showHud` | `true` | Show the timer |
| `showWorldRecordInHud` | `true` | Show the world record under the timer |

## Help and feedback

Found a bug, or have an idea for the mod? Tell us in the [BlockSpeedRun Discord](https://discord.gg/mPwPDSJuzE), or [open an issue](https://github.com/eypark930/BlockSpeedRunMod/issues).

## Installing

Put the jar in your `mods` folder, using Fabric Loader 0.14.0 or newer for Minecraft 1.16.5. Nothing else is needed: the parts of Fabric API it uses are inside the jar. It runs on Java 8 and up.

## Building

Needs only a JDK 21+ to start Gradle: the build downloads the Java it needs (`gradle/gradle-daemon-jvm.properties`).

```bash
./gradlew build        # build/libs/blockspeedrun-timer-<version>.jar
./gradlew runClient    # start Minecraft 1.16.5 with the mod
```

### Notes for 1.16.5

- The code is compiled for Java 8, which is what the Minecraft launcher runs 1.16.5 on. No `java.net.http`, records, `List.of` and so on.
- `ItemIds` maps the items renamed since 1.16.5 (grass, grass path, scute, chain) to the ids the website uses.
- `MinecraftMixin` marks the moment a world is created, which is how the mod tells a new world from an old one.
- The timer is armed once the server has sent the inventory, the last thing it does on join. By then the world's age is known too, so an old server world isn't mistaken for a new one.
