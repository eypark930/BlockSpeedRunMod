# BlockSpeedRun Timer

A [Legacy Fabric](https://legacyfabric.net) mod for **Minecraft 1.6.4** that times item and achievement speedruns for [BlockSpeedRun](https://blockspeedrun.com). This branch is the 1.6.4 version; the one for current Minecraft is on `main`, and both work the same way.

1. On the title screen, click **BlockSpeedRun** (or press **B** in game) and pick any block or item, or click **Show: Items** at the top left to pick an achievement instead.
2. Create a new world. If you left the seed box empty (Random Seed), the timer starts the moment the world appears. If you typed a seed (Set Seed), it waits at 0.000 until you first move (or get moved), look around or press a key in the world.
3. The moment the item lands in your inventory or hotbar, or you complete the achievement, the timer stops, plays a sound and posts your times in chat with a **[Submit on BlockSpeedRun]** link. The link fills in your time, Minecraft version and world seed on the website.
4. The F3 screen opens by itself, and chat shows the world's seed, ready for the end of your video. To copy the seed, open chat and click it. On a server only the F3 screen opens, because servers don't tell players their seed. So that F3 doesn't cover your final time, a timer in a top corner moves to the bottom right while F3 is open after a run.

The mod never uploads anything. Submitting a run is still up to you, on the website.

## The timer

Shown in the top-right corner, below the achievement popup so that never covers it. To move it to another corner, click **Timer: top right** at the top right of the picker; each click moves it to the next corner. For a finer position, see `hudOffsetX` and `hudOffsetY` under [Settings](#settings).

Both clocks start together. When depends on the seed box on the Create New World screen:

- **Empty, or `0`, which this version also treats as empty (Random Seed):** when the world loads, meaning the first frame you see the world after the loading screen. Standing still counts.
- **Filled in (Set Seed):** on your **first input or movement** in the new world: a movement, jump or sneak key, attacking or using, opening the inventory, dropping an item, picking a hotbar slot, scrolling the hotbar, or turning the camera. Until then the timer shows 0.000 and *Starts when you move*. Movement you didn't cause starts it too, such as falling after spawning in the air, or being pushed by a mob or water. If you get the item before the clocks start, the run ends right away at 0.001 IGT and RTA. Chat, the player list, F3, screenshots and the pause menu don't start it.

*Re-Create* fills in the old world's seed, so it counts as a Set Seed. The mod can't tell how a server's seed was picked, so on a server both clocks start on your first input or movement. The Random Seed / Set Seed button in the picker only chooses which leaderboard you see and submit to; it doesn't change when the timer starts.

| | Stops counting |
| --- | --- |
| **RTA** (real time) | Never, until you get the item or complete the achievement |
| **IGT** (in-game time) | While the game is paused (pause menu, or an unfocused window with pause-on-lost-focus) |

To change the item mid-run, press **B** and pick another one: the run switches to it and the clocks keep going. That doesn't work for an item you've already had in your inventory during the run, or once the run in that world is over; the item is then your target from the next world.

Only a **new** world starts the timer: rejoining an old singleplayer world doesn't. On a server, joining a world younger than 30 seconds starts it. If you already have the item when you join, it doesn't start, except in a new Set Seed world, where the run ends at 0.001. Leaving the world mid-run abandons it, unless it is for [All Achievements](#achievements). A **Restart timer** key (unbound by default, see Options > Controls > BlockSpeedRun) resets the run on the spot; it starts again on your next input or movement.

## Achievements

**Show: Items** at the top left of the picker switches the grid to every achievement in this version of Minecraft, and back. Point at one to see what it asks for. The timer, leaderboards and submit link work the same way as for items.

- This version of Minecraft keeps one list of achievements for all your worlds together, and only shows its popup the first time. The mod keeps its own list for each world, so you can race for one you already have. Like in the game, an achievement only counts once the one before it is done, and here that has to be in the same world: *Getting Wood* needs *Taking Inventory* first.
- The timer stops when you complete the achievement in this world. One you already completed in this world can't be the target there.
- For your video, the rules ask for an empty achievements screen at the start. Before the run, close Minecraft and move the `stats` folder out of your `.minecraft` folder. Put it back later to have your old achievements again.
- **All Achievements** is the first in the grid. Its timer only stops once all 27 are completed in the same world, and shows how many are done. Versions with different achievements have their own leaderboard: this one's is *All Achievements (1.1–1.6)*.
- An All Achievements run needs a world that was created with the mod installed, and where none were completed when it began.
- You don't have to finish it in one sitting. Leave the singleplayer world and the run carries on when you come back: RTA kept counting while you were away, IGT didn't. It's kept in `blockspeedrun-run.json` in the world's folder. Other runs, and runs on a server, are abandoned when you leave.

## Choosing your spawn (Set Seed)

In a Set Seed world you can choose where you start. On the Create New World screen, type a seed, then fill in **Spawn X** and **Spawn Z** under **More World Options**. The boxes stay off until there's a seed: Random Seed worlds always use the world's own spawn.

- You can't choose the height (Y). You start where the game itself would put you at those coordinates: on the highest block that isn't leaves. Under a tree that's the ground, or the treetop if there's no room for you below. In water it's the bottom.
- You can only pick a spot the game itself could start you at: at most 10 blocks below and 9 above the world's own spawn, in X and in Z.
- Pick anywhere else and you start at the normal spawn, with a chat message saying which X and Z you can pick in that world.
- Type the middle of a block, like `120.5` or `-43.5`, or its whole number (`120`, `-44`). You start in the middle of the block either way.
- Leave one box blank to keep the world spawn's own X or Z. Leave both blank for the normal spawn.
- The world spawn doesn't move, so compasses still point to it and you respawn around it as usual.
- Falling, sinking or being pushed counts as movement, so the timer starts right away. Pick solid, dry ground.

## The recap

Once a run is over, chat tells you how the other items you picked up along the way compare with their own leaderboards. Nothing is said during the run, so it can't distract you. It has two parts, each with its own button at the bottom of the picker:

- **Recap world records:** items you got faster than their world record, and items nobody has a run for yet.
- **Recap top times:** items with a time in the top 5 or top 10, with the place it would take. World records are listed here too if the first part is off.

Each item's time is its IGT from the start of the run until it was first in your inventory. Point at an item to see its RTA too, and click it to submit the run, with its time filled in. Items you had before the run don't count. The recap uses the board you picked, Random Seed or Set Seed, like the submit link does.

Giving up on a run? Type `/endcurrentrun` in chat to end it and get its recap. It works without cheats and on servers. Leaving the world or restarting the timer mid-run doesn't show one.

## Leaderboards in game

The picker shows, for the selected item and seed type (Random Seed / Set Seed):

- the world record time and holder, next to the item,
- the full leaderboard, fastest first (click a run to open it on the website),
- **Newest runs** for that item, and **Recent (all)**: the latest runs submitted anywhere on the site (click one to jump to its item).

Items with a world record get a gold dot in the grid. The filter button narrows the grid to items on the site or with a world record. Double-click an item to make it your target straight away.

All of it comes from the website's read-only API (`/api/v1/items`, `/api/v1/leaderboard`, `/api/v1/recent`), cached for a minute.

## Settings

`config/blockspeedrun.json`:

| Key | Default | |
| --- | --- | --- |
| `targetItem` | `""` | What you race for, e.g. `minecraft:clay_ball` or `advancement:achievement.buildPickaxe` (set from the picker) |
| `seedType` | `"random"` | `random` or `set`: which board you see |
| `apiBaseUrl` | `"https://blockspeedrun.com"` | The BlockSpeedRun site to read from, e.g. `http://localhost:3000` while developing the site |
| `showHud` | `true` | Show the timer |
| `hudPosition` | `"top_right"` | The timer's corner: `top_right`, `top_left`, `bottom_left` or `bottom_right` (set from the picker) |
| `hudOffsetX` | `0` | How many pixels to move the timer from its corner towards the middle, sideways. Useful if another mod's timer is in the same corner |
| `hudOffsetY` | `0` | The same, up or down |
| `showWorldRecordInHud` | `true` | Show the world record under the timer |
| `recapWorldRecords` | `true` | After a run, list the other items you got in world record time (set from the picker) |
| `recapTopPlaces` | `5` | After a run, list the items with a time in the top `5` or `10`; `0` for off (set from the picker) |

## Help and feedback

Found a bug, or have an idea for the mod? Tell us in the [BlockSpeedRun Discord](https://discord.gg/mPwPDSJuzE), or [open an issue](https://github.com/eypark930/BlockSpeedRunMod/issues).

## Installing

Put the jar in your `mods` folder, using Fabric Loader 0.14.0 or newer for Minecraft 1.6.4, installed with the [Legacy Fabric installer](https://legacyfabric.net). It doesn't work with Forge. Nothing else is needed: the parts of Legacy Fabric API it uses are inside the jar. It runs on Java 8.

## Building

Needs only a JDK 21+ to start Gradle: the build downloads the Java it needs (`gradle/gradle-daemon-jvm.properties`).

```bash
./gradlew build        # build/libs/blockspeedrun-timer-<version>.jar
./gradlew runClient    # start Minecraft 1.6.4 with the mod
```

### Notes for 1.6.4

- The code is close to 1.12.2, 1.8.9 and 1.7.10. Most calls that differ are in `Game`, and the rest is what Minecraft only got in 1.7:
  - Chat here is plain text. The `chat` package has the small part of 1.7's text classes the mod uses, and `ChatLinks` makes pieces of a message clickable by hiding a number in front of each word, as color codes.
  - Items only have a number. `assets/blockspeedrun/item_names.properties` has the name 1.7 gave each one.
  - Achievements are kept for all worlds together. `WorldAchievements` keeps a list for each world, in `blockspeedrun-achievements.json` in the world's folder.
- There is no Atum for this version, so the parts for it are left out.
- `legacy-fabric-keybindings-api-v1-common-1.5.2` in `build.gradle` is needed for 1.6.4 too: without it the game crashes at the title screen.
- It is compiled for Java 8 with Legacy Fabric's Yarn names. No `java.net.http`, records, `List.of` and so on.
- Before 1.13 many items shared one id and were told apart by a damage value. `ItemIds` turns both into the ids the website uses, with the table in `assets/blockspeedrun/item_ids.properties`.
- `MinecraftClientMixin` marks the moment a world is created, which is how the mod tells a new world from an old one. `CreateWorldScreenMixin` reads the seed box at that moment, and `GameRendererMixin` notices the first frame without the loading screen.
- The timer is armed once the server has sent the inventory, the last thing it does on join. By then the world's age is known too, so an old server world isn't mistaken for a new one.
- The finish sound is the level-up sound: the challenge fanfare only exists since 1.12.
