package com.blockspeedrun.timer;

import com.blockspeedrun.timer.api.ApiModels;
import com.blockspeedrun.timer.api.BlockSpeedRunApi;
import com.blockspeedrun.timer.chat.ClickEvent;
import com.blockspeedrun.timer.chat.LiteralText;
import com.blockspeedrun.timer.chat.Text;
import com.blockspeedrun.timer.chat.TranslatableText;
import com.blockspeedrun.timer.screen.TargetPickerScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.legacyfabric.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.advancement.Achievement;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Formatting;
import net.minecraft.world.WorldSaveHandler;
import org.lwjgl.input.Keyboard;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BlockSpeedRunClient implements ClientModInitializer {
	public static final String MOD_ID = "blockspeedrun";
	/** The BlockSpeedRun Discord server; this invite never expires. */
	public static final String DISCORD_URL = "https://discord.gg/mPwPDSJuzE";
	public static final Log LOGGER = new Log();
	public static final String VERSION = FabricLoader.getInstance().getModContainer(MOD_ID)
			.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("dev");
	/** The version of the game, e.g. "1.21.11". */
	public static final String MINECRAFT_VERSION = FabricLoader.getInstance().getModContainer("minecraft")
			.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("");

	/** On a server, a world counts as new while it is younger than this many ticks when the player joins. */
	private static final long NEW_SERVER_WORLD_TICKS = 20 * 30;
	/** A singleplayer world created longer ago than this without being joined doesn't start the timer. */
	private static final long CREATE_TIMEOUT_NANOS = 5L * 60 * 1_000_000_000;

	/** Arm the timer this long after joining even if the server never sent the inventory. */
	private static final int INVENTORY_TIMEOUT_TICKS = 40;
	/** How often a run for every advancement is saved, in case the game doesn't get to do it on the way out. */
	private static final int SAVE_TICKS = 20 * 5;
	/** Moving less than this many blocks in a tick is rounding, not movement. */
	private static final double MIN_MOVE = 0.001;
	/** The command that gives up on a run and shows its recap, without the slash. Only the mod knows it; the server never gets it. */
	public static final String END_RUN_COMMAND = "endcurrentrun";
	/** Clicking the seed in chat sends this with the seed after it: chat can't copy text by itself in this version. The server never gets it either. */
	private static final String COPY_SEED_COMMAND = "blockspeedrun-copy-seed";
	/** How long after the player's chunk arrives the server may take to undo their sinking; see {@link #isSinking}. */
	private static final int CHUNK_SETTLE_TICKS = 20;

	public static final SpeedrunTimer TIMER = new SpeedrunTimer();
	/** When the player first had each item in their inventory since the run was armed, by item id. */
	private static final Map<String, RunRecap.Pickup> obtained = new LinkedHashMap<>();
	/** Changes when a recap that is still loading must not be shown any more. */
	private static int recapNumber;

	private static KeyBinding openMenuKey;
	private static KeyBinding restartKey;
	/** Set on join; the timer is armed once the server has sent the world's age and the player's inventory. */
	private static boolean pendingStart;
	private static boolean inventorySynced;
	private static int ticksSinceJoin;
	/** System.nanoTime() when "Create New World" was pressed, or 0. Tells a new world from an old one. */
	private static long worldCreatedAt;
	/** What the seed box held when "Create New World" was pressed, until that world is created; or null. */
	private static String seedBox;
	/** Whether the new world got a random seed: the seed box was empty. */
	private static boolean seedLeftEmpty;
	/** System.nanoTime() at the first frame that showed the world after joining, or 0. */
	private static long worldSeenAt;
	/** Whether nothing was completed yet when the run was armed, so it can be for every advancement. */
	private static boolean startedClean;
	/** Where a run for every advancement is kept while the player is away from this world; null outside singleplayer. */
	private static Path runFile;
	private static int ticksSinceSave;
	/** Where the server last put the player. */
	private static double serverX, serverY, serverZ;
	/** How many more ticks the player may still be where they sank to while their chunk was missing. */
	private static int settleTicks;

	@Override
	public void onInitializeClient() {
		ModConfig.load();
		BlockSpeedRunApi.items(); // warm the cache so the picker opens with records already loaded

		openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.blockspeedrun.open_menu", Keyboard.KEY_B));
		restartKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.blockspeedrun.restart", Keyboard.KEY_NONE));
	}

	/** Called when the player joins a world or server. */
	public static void onJoin() {
		TIMER.reset();
		WorldAchievements.onJoin();
		recapNumber++;
		pendingStart = true;
		inventorySynced = false;
		worldSeenAt = 0;
		settleTicks = 0;
		ticksSinceJoin = 0;
	}

	/** Called when the server sends the player's inventory, the last thing it does on join. */
	public static void onInventorySynced() {
		inventorySynced = true;
	}

	/** Called when the server has put the player somewhere: on join, after a teleport, or to correct their position. */
	public static void onServerPosition() {
		PlayerEntity player = Game.player(MinecraftClient.getInstance());
		serverX = player.x;
		serverY = player.y;
		serverZ = player.z;
		settleTicks = 0;
	}

	/** Called when the player leaves a world or server. */
	public static void onLeave() {
		pendingStart = false;
		recapNumber++;
		saveRun();
		runFile = null;
		if (TIMER.state() == SpeedrunTimer.State.READY || TIMER.state() == SpeedrunTimer.State.RUNNING) TIMER.reset();
	}

	/** Called when the player does what an achievement asks for, also if they completed it before. */
	public static void onAchieved(Achievement achievement) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (Game.player(client) == null || !WorldAchievements.onAchieved(client, achievement)) return;
		// Items may have arrived since the last tick; the recap needs them too.
		recordObtained(Game.player(client));
		finishIfObtained(client);
	}

	/** Called at the end of every client tick. */
	public static void tick(MinecraftClient client) {
		Game.runQueuedTasks();
		while (openMenuKey.wasPressed()) {
			if (client.currentScreen == null) client.setScreen(new TargetPickerScreen(null));
		}
		while (restartKey.wasPressed()) {
			if (Game.player(client) != null) startRun(client, true, false);
		}

		PlayerEntity player = Game.player(client);
		if (player == null || client.world == null) return;

		if (pendingStart && (inventorySynced || ++ticksSinceJoin > INVENTORY_TIMEOUT_TICKS)) {
			pendingStart = false;
			long created = worldCreatedAt;
			boolean randomSeed = seedLeftEmpty;
			worldCreatedAt = 0;
			seedLeftEmpty = false;
			if (client.isInSingleplayer()) {
				runFile = worldFolder(client).resolve("blockspeedrun-run.json");
				Path achievements = worldFolder(client).resolve("blockspeedrun-achievements.json");
				// Singleplayer: only a world created just now counts, or one where a run for every advancement was left.
				if (created != 0 && System.nanoTime() - created < CREATE_TIMEOUT_NANOS) {
					WorldAchievements.startWorld(achievements);
					startRun(client, false, randomSeed);
				} else {
					WorldAchievements.loadWorld(achievements);
					resumeRun(client);
				}
			} else if (client.world.getLastUpdateTime() < NEW_SERVER_WORLD_TICKS) {
				// A server doesn't say how its seed was picked: wait for the first input or movement.
				WorldAchievements.startWorld(null);
				startRun(client, false, false);
			}
		}

		// A key held since the world loaded (e.g. W) moves the player without a fresh key press.
		if (TIMER.state() == SpeedrunTimer.State.READY) {
			KeyBinding held = gameplayKeyDown(client);
			if (held != null) onPlayerInput("held " + held.translationKey);
		}
		// So does anything that moves the player without a key: a fall after spawning in the air, water, a mob's push.
		if (!Game.isPaused(client) && !isSinking(player) && worldSeenAt != 0 && hasMoved(player)) startSetSeedRun(client, "movement");

		// Back in a world with a run that was left, IGT waits for the world to come into view.
		TIMER.setPaused(Game.isPaused(client) || worldSeenAt == 0);
		recordObtained(Game.player(client));
		finishIfObtained(client);
		if (++ticksSinceSave >= SAVE_TICKS) saveRun();
	}

	private static Path worldFolder(MinecraftClient client) {
		return ((WorldSaveHandler) client.getServer().worlds[0].getSaveHandler()).method_198().toPath();
	}

	/** Saves a run for every advancement, so the player can leave the world and carry on later. */
	private static void saveRun() {
		ticksSinceSave = 0;
		if (runFile == null || TIMER.state() != SpeedrunTimer.State.RUNNING || !Advancements.ALL.equals(TIMER.targetItem())) return;
		new SavedRun(TIMER, obtained.values()).save(runFile);
	}

	/** Forgets the saved run: it's over, or for something else now. */
	private static void forgetSavedRun() {
		if (runFile != null) SavedRun.delete(runFile);
	}

	/** Carries on the run for every advancement that was left in this world, if there is one. */
	private static void resumeRun(MinecraftClient client) {
		SavedRun saved = SavedRun.load(runFile);
		if (saved == null) return;
		recapNumber++;
		obtained.clear();
		saved.obtained.forEach((id, times) -> obtained.put(id, new RunRecap.Pickup(id, times[0], times[1])));
		startedClean = true;
		TIMER.resume(saved.target, saved.seedType, Math.max(saved.igtMs, System.currentTimeMillis() - saved.startedAt), saved.igtMs);
		chat(client, prefix().append(new TranslatableText("blockspeedrun.chat.resumed", Goal.of(saved.target).name(),
				colored(new LiteralText(TimeFormat.format(TIMER.igtMillis())), Formatting.GREEN),
				colored(new LiteralText(TimeFormat.format(TIMER.rtaMillis())), Formatting.AQUA))));
		BlockSpeedRunApi.items();
	}

	/** Whether the player has the item, or has completed the advancement or all of them in this world. */
	private static boolean isReached(PlayerEntity player, Goal goal) {
		return goal.isItem() ? hasItem(player, goal.icon()) : Advancements.isCompleted(goal.id);
	}

	/** Ends the run if the player has reached the goal, even if a set seed run is still waiting to start. */
	private static void finishIfObtained(MinecraftClient client) {
		if (!TIMER.canFinish()) return;
		Goal target = Goal.of(TIMER.targetItem());
		if (target == null || !isReached(Game.player(client), target)) return;
		TIMER.finish();
		if (target.isItem()) obtained.put(target.id, new RunRecap.Pickup(target.id, TIMER.igtMillis(), TIMER.rtaMillis()));
		forgetSavedRun();
		announceFinish(client, target);
		announceSeed(client);
		showDebugScreen(client);
		showRecap(client, target.id);
	}

	/** Remembers when the player first had each item during the run: for the recap, and so it can't switch to an item they already got. */
	private static void recordObtained(PlayerEntity player) {
		if (!TIMER.inProgress()) return;
		// Like the run itself, an item that arrives before the clocks of a set seed run start takes 0.001.
		long min = TIMER.canFinish() ? 1 : 0;
		recordObtained(player, Math.max(min, TIMER.igtMillis()), Math.max(min, TIMER.rtaMillis()));
	}

	private static void recordObtained(PlayerEntity player, long igt, long rta) {
		PlayerInventory inventory = player.inventory;
		for (int i = 0; i < inventory.getInvSize(); i++) {
			ItemStack stack = inventory.getInvStack(i);
			if (Game.isEmpty(stack)) continue;
			String id = ItemIds.of(stack);
			if (!obtained.containsKey(id)) obtained.put(id, new RunRecap.Pickup(id, igt, rta));
		}
	}

	/**
	 * Called when the player picks a goal in the picker. A run in progress switches to it and its
	 * clocks carry on, unless it was already reached: getting an item again would end the run too
	 * late, and an advancement can't be completed twice. Then, or when the run in this world is
	 * over, the goal is for the next world. So is every advancement at once, if some were completed
	 * before the run.
	 */
	public static void onTargetPicked(MinecraftClient client) {
		if (Game.player(client) == null || client.world == null) return;
		ModConfig config = ModConfig.get();
		Goal target = config.hasTarget() ? Goal.of(config.targetItem) : null;
		if (target == null) return;
		// Either goal may have been reached since the last tick.
		recordObtained(Game.player(client));
		finishIfObtained(client);
		boolean switching = !config.targetItem.equals(TIMER.targetItem());
		if (TIMER.state() == SpeedrunTimer.State.FINISHED) {
			if (switching) chat(client, prefix().append(new TranslatableText("blockspeedrun.chat.run_over", target.name())));
			return;
		}
		if (!TIMER.inProgress()) return;
		if (switching && target.isAll() && !startedClean) {
			chat(client, prefix().append(new TranslatableText("blockspeedrun.chat.all_needs_new_world", target.name())));
			return;
		}
		if (switching && (target.isItem() ? obtained.containsKey(target.id) : Advancements.isCompleted(target.id))) {
			chat(client, prefix().append(new TranslatableText(target.isItem() ? "blockspeedrun.chat.already_got" : "blockspeedrun.chat.already_completed", target.name())));
			return;
		}
		TIMER.retarget(config.targetItem, config.seedType);
		if (!target.isAll()) forgetSavedRun();
		if (switching) chat(client, prefix().append(new TranslatableText("blockspeedrun.chat.switched", target.name())));
	}

	/** The text key for what the item is to the player: the current target, the next world's, or null for neither. */
	public static String targetLabel(String id) {
		String current = TIMER.state() == SpeedrunTimer.State.IDLE ? "" : TIMER.targetItem();
		if (TIMER.inProgress() && id.equals(current)) return "blockspeedrun.picker.is_target";
		if (!id.equals(ModConfig.get().targetItem)) return null;
		return current.isEmpty() || id.equals(current) ? "blockspeedrun.picker.is_target" : "blockspeedrun.picker.is_next_target";
	}

	/** Called for each frame that shows the world, without the loading screen. */
	public static void onWorldFrame() {
		if (worldSeenAt != 0) return;
		worldSeenAt = System.nanoTime();
		startIfWorldSeen();
	}

	/**
	 * Starts a random seed run as of the first frame that showed the world. The timer is sometimes
	 * armed a moment after that frame, so this runs then too.
	 */
	private static void startIfWorldSeen() {
		if (TIMER.state() != SpeedrunTimer.State.READY || !TIMER.startsOnWorldLoad() || worldSeenAt == 0) return;
		TIMER.start(worldSeenAt);
		LOGGER.info("Run started by the world load (random seed)");
	}

	/**
	 * Called on the player's input in the world (a gameplay key or button, turning the camera,
	 * scrolling the hotbar): after joining a new world, the first input or movement starts the
	 * clocks of a set seed run.
	 */
	public static void onPlayerInput(String source) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (Game.player(client) == null) return;
		if (client.currentScreen != null || Game.isPaused(client)) return;
		startSetSeedRun(client, source);
	}

	/** Starts the clocks of a set seed run that is waiting for the first input or movement. */
	private static void startSetSeedRun(MinecraftClient client, String source) {
		if (TIMER.state() != SpeedrunTimer.State.READY || TIMER.startsOnWorldLoad()) return;
		// The item, or others, may have arrived since the last tick, before this.
		recordObtained(Game.player(client));
		finishIfObtained(client);
		if (TIMER.state() != SpeedrunTimer.State.READY) return;
		TIMER.start(System.nanoTime());
		LOGGER.info("Run started by the first input or movement: {}", source);
	}

	/**
	 * True while the player only sinks because their chunk isn't there yet. The world is shown before
	 * the chunk arrives, and until then the game slowly lowers the player, into the ground if there is
	 * any. The server then puts them back, some time after the chunk arrived. If there is no ground
	 * where the server put them, they are really falling.
	 */
	private static boolean isSinking(PlayerEntity player) {
		if (!Game.isChunkLoaded(player)) {
			settleTicks = CHUNK_SETTLE_TICKS;
			return true;
		}
		if (settleTicks == 0) return false;
		settleTicks--;
		double x = serverX - player.x;
		double y = serverY - player.y;
		double z = serverZ - player.z;
		if (x * x + y * y + z * z > MIN_MOVE * MIN_MOVE && Game.hasGround(player, x, y, z)) return true;
		settleTicks = 0;
		return false;
	}

	/** True when the player's position changed during this tick, whatever moved them. Being teleported by the server doesn't count. */
	private static boolean hasMoved(PlayerEntity player) {
		double x = player.x - player.prevX;
		double y = player.y - player.prevY;
		double z = player.z - player.prevZ;
		return x * x + y * y + z * z > MIN_MOVE * MIN_MOVE;
	}

	/** Called with the code of a key or mouse button pressed in game (not in a menu). */
	public static void onKeyPressed(int key) {
		if (key == Keyboard.KEY_NONE || TIMER.state() != SpeedrunTimer.State.READY) return;
		// The hotbar slots are always on the number keys in this version.
		if (key >= Keyboard.KEY_1 && key <= Keyboard.KEY_9) {
			onPlayerInput("hotbar slot");
			return;
		}
		for (KeyBinding mapping : gameplayKeys(MinecraftClient.getInstance())) {
			if (mapping.code == key) {
				onPlayerInput(mapping.translationKey);
				return;
			}
		}
	}

	private static KeyBinding gameplayKeyDown(MinecraftClient client) {
		for (KeyBinding mapping : gameplayKeys(client)) {
			if (mapping.pressed) return mapping;
		}
		return null;
	}

	/** Keys that act in the world. Chat, the player list, screenshots, F3 and the like don't start a run. */
	private static List<KeyBinding> gameplayKeys(MinecraftClient client) {
		GameOptions o = client.options;
		List<KeyBinding> keys = new ArrayList<>(Arrays.asList(o.forwardKey, o.leftKey, o.backKey, o.rightKey, o.jumpKey,
				o.sneakKey, o.inventoryKey, o.dropKey, o.useKey, o.attackKey, o.pickItemKey));
		return keys;
	}

	/** Called when a new singleplayer world is created. */
	public static void onWorldCreated() {
		String seed = seedBox;
		seedBox = null;
		seedLeftEmpty = seed != null && !isSetSeed(seed);
		worldCreatedAt = System.nanoTime();
	}

	/** Whether a world created with this in the seed box gets a set seed, not a random one. */
	public static boolean isSetSeed(String seed) {
		// This version picks a random seed for "0" too.
		return !seed.isEmpty() && !isZero(seed);
	}

	/** Called with the contents of the seed box when a world is created on the Create New World screen. */
	public static void onSeedChosen(String seed) {
		seedBox = seed;
	}

	private static boolean isZero(String seed) {
		try {
			return Long.parseLong(seed) == 0;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	/**
	 * Arms a run for the picked goal, unless none is picked or the player already reached it. The
	 * clocks start from when the world came into view if {@code onWorldLoad}, else on the player's
	 * next input or movement. In a new set seed world an item the player already holds was picked up while the
	 * world loaded, so that run is armed too, and ends at once.
	 */
	public static void startRun(MinecraftClient client, boolean manual, boolean onWorldLoad) {
		ModConfig config = ModConfig.get();
		Goal target = config.hasTarget() ? Goal.of(config.targetItem) : null;
		if (target == null) {
			if (manual) chat(client, prefix().append(new TranslatableText("blockspeedrun.chat.no_target")));
			return;
		}
		boolean newSetSeedWorld = !manual && !onWorldLoad && client.isInSingleplayer();
		// Some were completed before the run, so it can't be for all of them. A run in progress carries on.
		if (target.isAll() && !WorldAchievements.isClean()) {
			chat(client, prefix().append(new TranslatableText("blockspeedrun.chat.all_needs_new_world", target.name())));
			return;
		}
		if (!newSetSeedWorld && Game.player(client) != null && isReached(Game.player(client), target)) {
			chat(client, prefix().append(new TranslatableText(target.isItem() ? "blockspeedrun.chat.already_have" : "blockspeedrun.chat.already_completed", target.name())));
			TIMER.reset();
			forgetSavedRun();
			return;
		}
		recapNumber++;
		obtained.clear();
		forgetSavedRun();
		startedClean = WorldAchievements.isClean();
		TIMER.arm(config.targetItem, config.seedType, onWorldLoad);
		// What the player had before the run doesn't get a time.
		if (!newSetSeedWorld && Game.player(client) != null) recordObtained(Game.player(client), 0, 0);
		startIfWorldSeen();
		BlockSpeedRunApi.items();
	}

	/** The item with this id, as the website writes it, or null when this version doesn't have it. */
	public static ItemStack targetItem(String id) {
		return ItemIds.stack(id);
	}

	/**
	 * True when the item is anywhere in the inventory or hotbar. One still on the cursor, e.g. just
	 * taken out of a crafting result slot, doesn't count until it's put down in a slot.
	 */
	private static boolean hasItem(PlayerEntity player, ItemStack item) {
		String id = ItemIds.of(item);
		PlayerInventory inventory = player.inventory;
		for (int i = 0; i < inventory.getInvSize(); i++) {
			ItemStack stack = inventory.getInvStack(i);
			if (!Game.isEmpty(stack) && ItemIds.of(stack).equals(id)) return true;
		}
		return false;
	}

	private static void announceFinish(MinecraftClient client, Goal goal) {
		long igt = TIMER.igtMillis();
		long rta = TIMER.rtaMillis();
		Game.playFinishSound(client);

		Text msg = prefix().append(new TranslatableText(goal.isItem() ? "blockspeedrun.chat.finished" : "blockspeedrun.chat.completed",
				colored(new LiteralText(goal.name()), Formatting.WHITE),
				colored(new LiteralText(TimeFormat.format(igt)), Formatting.GREEN),
				colored(new LiteralText(TimeFormat.format(rta)), Formatting.AQUA)));

		ApiModels.Item site = BlockSpeedRunApi.itemFor(TIMER.targetItem());
		if (site != null) {
			ApiModels.Record wr = site.records == null ? null : site.records.forSeed(TIMER.seedType());
			if (wr == null || igt < wr.timeMs) {
				Text beatsWr = colored(new TranslatableText("blockspeedrun.chat.beats_wr"), Formatting.GOLD);
				beatsWr.getStyle().setBold(true);
				msg.append(new LiteralText(" ")).append(beatsWr);
			}
			msg.append(new LiteralText(" ")).append(link("blockspeedrun.chat.submit", Formatting.YELLOW,
					BlockSpeedRunApi.submitUrl(site.id, TIMER.seedType(), igt, rta, worldSeed(client))));
		}
		msg.append(new LiteralText(" ")).append(link("blockspeedrun.chat.discord", Formatting.BLUE, DISCORD_URL));
		chat(client, msg);
	}

	/** The seed of the singleplayer world the player is in, or null on a server, which doesn't tell players its seed. */
	private static String worldSeed(MinecraftClient client) {
		return client.isInSingleplayer() ? Long.toString(client.getServer().worlds[0].getSeed()) : null;
	}

	/** Puts the world's seed in chat, to copy with a click. A server doesn't tell players its seed, so there it says nothing. */
	private static void announceSeed(MinecraftClient client) {
		String seed = worldSeed(client);
		if (seed == null) return;
		Text link = colored(new LiteralText("[" + seed + "]"), Formatting.GREEN);
		link.getStyle().setUnderline(true).setClickEvent(ClickEvent.runCommand("/" + COPY_SEED_COMMAND + " " + seed))
				.setHoverEvent(new TranslatableText("blockspeedrun.chat.copy_seed").asUnformattedString());
		chat(client, prefix().append(new TranslatableText("blockspeedrun.chat.seed", link)));
	}

	static boolean isDebugScreenShown(MinecraftClient client) {
		return client.options.debugEnabled;
	}

	/** Shows the F3 screen, like pressing F3, unless it's already on. */
	private static void showDebugScreen(MinecraftClient client) {
		client.options.debugEnabled = true;
	}

	/**
	 * Called with each command the player sends, without the slash. Returns true for the mod's own
	 * commands, which must not go to the server.
	 */
	public static boolean onCommand(String command) {
		if (command.startsWith(COPY_SEED_COMMAND + " ")) {
			Screen.setClipboard(command.substring(COPY_SEED_COMMAND.length() + 1));
			return true;
		}
		if (!command.trim().equalsIgnoreCase(END_RUN_COMMAND)) return false;
		endCurrentRun(MinecraftClient.getInstance());
		return true;
	}

	/** Gives up on the run in progress and shows its recap. */
	private static void endCurrentRun(MinecraftClient client) {
		if (!TIMER.inProgress()) {
			chat(client, prefix().append(new TranslatableText("blockspeedrun.chat.no_run")));
			return;
		}
		// The item, or others, may have arrived since the last tick.
		recordObtained(Game.player(client));
		finishIfObtained(client);
		if (!TIMER.inProgress()) return;
		Goal target = Goal.of(TIMER.targetItem());
		chat(client, prefix().append(new TranslatableText("blockspeedrun.chat.run_ended",
				colored(new LiteralText(target == null ? TIMER.targetItem() : target.name()), Formatting.WHITE),
				colored(new LiteralText(TimeFormat.format(TIMER.igtMillis())), Formatting.GREEN),
				colored(new LiteralText(TimeFormat.format(TIMER.rtaMillis())), Formatting.AQUA))));
		TIMER.reset();
		forgetSavedRun();
		ModConfig config = ModConfig.get();
		if (!config.recapWorldRecords && config.recapTopPlaces() == 0) {
			chat(client, prefix().append(new TranslatableText("blockspeedrun.chat.recap_off")));
			return;
		}
		showRecap(client, null);
	}

	/**
	 * Tells the player which items they picked up in record time during the run that just ended, once
	 * the current records have loaded. {@code finishedItem} is the id of the goal the run was for, or null if
	 * the player gave up.
	 */
	private static void showRecap(MinecraftClient client, String finishedItem) {
		ModConfig config = ModConfig.get();
		boolean worldRecords = config.recapWorldRecords;
		int topPlaces = config.recapTopPlaces();
		if (!worldRecords && topPlaces == 0) return;
		List<RunRecap.Pickup> pickups = new ArrayList<>(obtained.values());
		String seedType = "set".equals(TIMER.seedType()) ? "set" : "random";
		String worldSeed = worldSeed(client);
		int number = ++recapNumber;
		BlockSpeedRunApi.items().whenComplete((list, error) -> Game.runOnMainThread(client, () -> {
			// Never during another run: it would distract the player.
			if (number != recapNumber) return;
			if (error != null || !BlockSpeedRunApi.itemsLoaded()) {
				chat(client, prefix().append(new TranslatableText("blockspeedrun.recap.offline", config.baseUrl())));
				return;
			}
			RunRecap recap = RunRecap.of(pickups, BlockSpeedRunApi::itemFor, seedType, finishedItem, worldRecords, topPlaces);
			Text board = new TranslatableText("blockspeedrun.picker.seed." + seedType);
			if (!recap.worldRecords.isEmpty()) {
				chat(client, prefix().append(new TranslatableText("blockspeedrun.recap.world_records", board, recapItems(recap.worldRecords, seedType, worldSeed, false))));
			}
			if (!recap.firstRuns.isEmpty()) {
				chat(client, prefix().append(new TranslatableText("blockspeedrun.recap.first_runs", board, recapItems(recap.firstRuns, seedType, worldSeed, false))));
			}
			if (!recap.topTimes.isEmpty()) {
				chat(client, prefix().append(new TranslatableText("blockspeedrun.recap.top_times", topPlaces, board, recapItems(recap.topTimes, seedType, worldSeed, true))));
			}
			if (recap.isEmpty()) {
				chat(client, prefix().append(new TranslatableText(finishedItem == null ? "blockspeedrun.recap.nothing_ended" : "blockspeedrun.recap.nothing", board)));
			}
		}));
	}

	/** The items with their times, separated by commas. */
	private static Text recapItems(List<RunRecap.Entry> entries, String seedType, String worldSeed, boolean places) {
		Text items = new LiteralText("");
		for (RunRecap.Entry entry : entries) {
			if (entry != entries.get(0)) items.append(colored(new LiteralText(", "), Formatting.GRAY));
			items.append(recapItem(entry, seedType, worldSeed, places));
		}
		return items;
	}

	/** One item with its time, and its place or the record it beat. Click it to submit the run. */
	private static Text recapItem(RunRecap.Entry entry, String seedType, String worldSeed, boolean places) {
		ItemStack stack = targetItem(entry.pickup.itemId);
		Text text = new LiteralText("");
		if (places) text.append(colored(new LiteralText("#" + entry.place + " "), Formatting.GOLD));
		text.append(colored(new LiteralText(stack == null ? entry.site.name : itemName(stack)), Formatting.WHITE));
		text.append(colored(new LiteralText(" " + TimeFormat.format(entry.pickup.igtMs)), Formatting.GREEN));
		if (!places && entry.record != null) {
			text.append(new LiteralText(" ")).append(colored(new TranslatableText("blockspeedrun.recap.was", entry.record.time), Formatting.GRAY));
		}
		String url = BlockSpeedRunApi.submitUrl(entry.site.id, seedType, entry.pickup.igtMs, entry.pickup.rtaMs, worldSeed);
		String hover = new TranslatableText("blockspeedrun.recap.times", TimeFormat.format(entry.pickup.igtMs), TimeFormat.format(entry.pickup.rtaMs)).asUnformattedString()
				+ "\n" + (entry.record == null ? new TranslatableText("blockspeedrun.recap.no_record")
						: new TranslatableText("blockspeedrun.recap.record", entry.record.time, entry.record.player)).asUnformattedString()
				+ "\n" + new TranslatableText("blockspeedrun.recap.submit").asUnformattedString();
		text.getStyle().setClickEvent(ClickEvent.openUrl(url)).setHoverEvent(hover);
		return text;
	}

	public static String itemName(ItemStack item) {
		return item.getCustomName();
	}

	private static Text colored(Text text, Formatting color) {
		text.getStyle().setFormatting(color);
		return text;
	}

	private static Text link(String key, Formatting color, String url) {
		Text text = colored(new TranslatableText(key), color);
		text.getStyle().setUnderline(true).setClickEvent(ClickEvent.openUrl(url)).setHoverEvent(BlockSpeedRunApi.shortUrl(url));
		return text;
	}

	private static void chat(MinecraftClient client, Text message) {
		client.inGameHud.getChatHud().addMessage(message.asFormattedString());
	}

	public static Text prefix() {
		return colored(new LiteralText("[BlockSpeedRun] "), Formatting.GOLD);
	}
}
