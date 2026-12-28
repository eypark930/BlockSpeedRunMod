package com.blockspeedrun.timer;

import com.blockspeedrun.timer.api.ApiModels;
import com.blockspeedrun.timer.api.BlockSpeedRunApi;
import com.blockspeedrun.timer.mixin.ToggleKeyMappingAccessor;
import com.blockspeedrun.timer.screen.TargetPickerScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.dimension.DimensionType;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class BlockSpeedRunClient implements ClientModInitializer {
	public static final String MOD_ID = "blockspeedrun";
	/** The BlockSpeedRun Discord server; this invite never expires. */
	public static final String DISCORD_URL = "https://discord.gg/mPwPDSJuzE";
	public static final Logger LOGGER = LogManager.getLogger("BlockSpeedRun");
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

	public static final SpeedrunTimer TIMER = new SpeedrunTimer();
	/** When the player first had each item in their inventory since the run was armed, by item id. */
	private static final Map<String, RunRecap.Pickup> obtained = new LinkedHashMap<>();
	/** Changes when a recap that is still loading must not be shown any more. */
	private static int recapNumber;

	private static KeyMapping openMenuKey;
	private static KeyMapping restartKey;
	/** Set on join; the timer is armed once the server has sent the world's age and the player's inventory. */
	private static boolean pendingStart;
	private static boolean inventorySynced;
	private static int ticksSinceJoin;
	/** System.nanoTime() when "Create New World" was pressed, or 0. Tells a new world from an old one. */
	private static long worldCreatedAt;
	/** Whether the seed box was empty when "Create New World" was pressed. */
	private static boolean seedLeftEmpty;
	/** The same for a world whose creation has only just begun, on the thread that creates it. */
	private static final ThreadLocal<Boolean> SEED_CHOICE = new ThreadLocal<>();
	/**
	 * The same for worlds made ahead of time, by folder name. SeedQueue makes them on a thread of
	 * its own while another world is being played, and the player joins them later, or never.
	 */
	private static final Map<String, Boolean> MADE_AHEAD = new ConcurrentHashMap<>();
	/** System.nanoTime() at the first frame that showed the world after joining, or 0. */
	private static long worldSeenAt;
	/** Whether nothing was completed yet when the run was armed, so it can be for every advancement. */
	private static boolean startedClean;
	/** Where a run for every advancement is kept while the player is away from this world; null outside singleplayer. */
	private static Path runFile;
	private static int ticksSinceSave;
	/** Whether the server has said yet which advancements are completed. It does so just after the inventory. */
	private static boolean advancementsKnown;

	@Override
	public void onInitializeClient() {
		ModConfig.load();
		BlockSpeedRunApi.items(); // warm the cache so the picker opens with records already loaded

		String category = "key.category.blockspeedrun.keys";
		openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.blockspeedrun.open_menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, category));
		restartKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.blockspeedrun.restart", InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), category));
	}

	/** Called when the player joins a world or server. */
	public static void onJoin() {
		TIMER.reset();
		Advancements.setCompleted(Collections.emptySet());
		advancementsKnown = false;
		recapNumber++;
		pendingStart = true;
		inventorySynced = false;
		worldSeenAt = 0;
		ticksSinceJoin = 0;
	}

	/** Called when the server sends the player's inventory, the last thing it does on join. */
	public static void onInventorySynced() {
		inventorySynced = true;
	}

	/** Called when the player leaves a world or server. */
	public static void onLeave() {
		pendingStart = false;
		recapNumber++;
		saveRun();
		runFile = null;
		if (TIMER.state() == SpeedrunTimer.State.READY || TIMER.state() == SpeedrunTimer.State.RUNNING) TIMER.reset();
	}

	/** Called when the server says which advancements are completed: once after joining, then whenever that changes. */
	public static void onAdvancements(Collection<String> completed) {
		Advancements.setCompleted(completed);
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) return;
		if (!advancementsKnown) {
			advancementsKnown = true;
			if (!client.hasSingleplayerServer() && !completed.isEmpty()) refuseIfCompleted(client);
		}
		// Items may have arrived since the last tick; the recap needs them too.
		recordObtained(client.player);
		finishIfObtained(client);
	}

	/** Called at the end of every client tick. */
	public static void tick(Minecraft client) {
		while (openMenuKey.consumeClick()) {
			if (client.screen == null) client.setScreen(new TargetPickerScreen(null));
		}
		while (restartKey.consumeClick()) {
			if (client.player != null) startRun(client, true, false);
		}

		Player player = client.player;
		if (player == null || client.level == null) return;

		if (pendingStart && (inventorySynced || ++ticksSinceJoin > INVENTORY_TIMEOUT_TICKS)) {
			pendingStart = false;
			long created = worldCreatedAt;
			boolean randomSeed = seedLeftEmpty;
			worldCreatedAt = 0;
			seedLeftEmpty = false;
			if (client.hasSingleplayerServer()) {
				runFile = worldFolder(client).resolve("blockspeedrun-run.json");
				// Singleplayer: only a world created just now counts, or one where a run for every advancement was left.
				if (created != 0 && System.nanoTime() - created < CREATE_TIMEOUT_NANOS) startRun(client, false, randomSeed);
				else resumeRun(client);
			} else if (client.level.getGameTime() < NEW_SERVER_WORLD_TICKS) {
				// A server doesn't say how its seed was picked: wait for the first input or movement.
				startRun(client, false, false);
			}
		}

		// A key held since the world loaded (e.g. W) moves the player without a fresh key press.
		if (TIMER.state() == SpeedrunTimer.State.READY) {
			KeyMapping held = gameplayKeyDown(client);
			if (held != null) onPlayerInput("held " + held.getName());
		}
		// So does anything that moves the player without a key: a fall after spawning in the air, water, a mob's push.
		if (worldSeenAt != 0 && !client.isPaused() && hasMoved(player)) startSetSeedRun(client, "movement");

		// Back in a world with a run that was left, IGT waits for the world to come into view.
		TIMER.setPaused(client.isPaused() || worldSeenAt == 0);
		recordObtained(client.player);
		finishIfObtained(client);
		if (++ticksSinceSave >= SAVE_TICKS) saveRun();
	}

	/** Takes back a run on a server that was armed before we knew what the player had completed there earlier. */
	private static void refuseIfCompleted(Minecraft client) {
		startedClean = Advancements.completedCount() == 0;
		Goal target = TIMER.inProgress() ? Goal.of(TIMER.targetItem()) : null;
		if (target == null || target.isItem()) return;
		if (target.isAll() ? startedClean : !isReached(client.player, target)) return;
		chat(client, prefix().append(new TranslatableComponent(target.isAll() ? "blockspeedrun.chat.all_needs_new_world" : "blockspeedrun.chat.already_completed", target.name())));
		TIMER.reset();
	}

	private static Path worldFolder(Minecraft client) {
		return client.getSingleplayerServer().getLevel(DimensionType.OVERWORLD).getLevelStorage().getFolder().toPath();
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
	private static void resumeRun(Minecraft client) {
		SavedRun saved = SavedRun.load(runFile);
		if (saved == null) return;
		recapNumber++;
		obtained.clear();
		saved.obtained.forEach((id, times) -> obtained.put(id, new RunRecap.Pickup(id, times[0], times[1])));
		startedClean = true;
		TIMER.resume(saved.target, saved.seedType, Math.max(saved.igtMs, System.currentTimeMillis() - saved.startedAt), saved.igtMs);
		chat(client, prefix().append(new TranslatableComponent("blockspeedrun.chat.resumed", Goal.of(saved.target).name(),
				new TextComponent(TimeFormat.format(TIMER.igtMillis())).withStyle(ChatFormatting.GREEN),
				new TextComponent(TimeFormat.format(TIMER.rtaMillis())).withStyle(ChatFormatting.AQUA))));
		BlockSpeedRunApi.items();
	}

	/** Whether the player has the item, or has completed the advancement or all of them in this world. */
	private static boolean isReached(Player player, Goal goal) {
		return goal.isItem() ? hasItem(player, goal.item()) : Advancements.isCompleted(goal.id);
	}

	/** Ends the run if the player has reached the goal, even if a set seed run is still waiting to start. */
	private static void finishIfObtained(Minecraft client) {
		if (!TIMER.canFinish()) return;
		Goal target = Goal.of(TIMER.targetItem());
		if (target == null || !isReached(client.player, target)) return;
		TIMER.finish();
		if (target.isItem()) obtained.put(target.id, new RunRecap.Pickup(target.id, TIMER.igtMillis(), TIMER.rtaMillis()));
		forgetSavedRun();
		announceFinish(client, target);
		announceSeed(client);
		showDebugScreen(client);
		showRecap(client, target.id);
	}

	/** Remembers when the player first had each item during the run: for the recap, and so it can't switch to an item they already got. */
	private static void recordObtained(Player player) {
		if (!TIMER.inProgress()) return;
		// Like the run itself, an item that arrives before the clocks of a set seed run start takes 0.001.
		long min = TIMER.canFinish() ? 1 : 0;
		recordObtained(player, Math.max(min, TIMER.igtMillis()), Math.max(min, TIMER.rtaMillis()));
	}

	private static void recordObtained(Player player, long igt, long rta) {
		Inventory inventory = player.inventory;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.isEmpty()) continue;
			String id = itemId(stack.getItem());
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
	public static void onTargetPicked(Minecraft client) {
		if (client.player == null || client.level == null) return;
		ModConfig config = ModConfig.get();
		Goal target = config.hasTarget() ? Goal.of(config.targetItem) : null;
		if (target == null) return;
		// Either goal may have been reached since the last tick.
		recordObtained(client.player);
		finishIfObtained(client);
		boolean switching = target != Goal.of(TIMER.targetItem());
		if (TIMER.state() == SpeedrunTimer.State.FINISHED) {
			if (switching) chat(client, prefix().append(new TranslatableComponent("blockspeedrun.chat.run_over", target.name())));
			return;
		}
		if (!TIMER.inProgress()) return;
		if (switching && target.isAll() && !startedClean) {
			chat(client, prefix().append(new TranslatableComponent("blockspeedrun.chat.all_needs_new_world", target.name())));
			return;
		}
		if (switching && (target.isItem() ? obtained.containsKey(target.id) : Advancements.isCompleted(target.id))) {
			chat(client, prefix().append(new TranslatableComponent(target.isItem() ? "blockspeedrun.chat.already_got" : "blockspeedrun.chat.already_completed", target.name())));
			return;
		}
		TIMER.retarget(config.targetItem, config.seedType);
		if (!target.isAll()) forgetSavedRun();
		if (switching) chat(client, prefix().append(new TranslatableComponent("blockspeedrun.chat.switched", target.name())));
	}

	/** The text key for what the goal is to the player: the current target, the next world's, or null for neither. */
	public static String targetLabel(Goal goal) {
		Goal current = TIMER.state() == SpeedrunTimer.State.IDLE ? null : Goal.of(TIMER.targetItem());
		if (TIMER.inProgress() && goal == current) return "blockspeedrun.picker.is_target";
		ModConfig config = ModConfig.get();
		if (!config.hasTarget() || goal != Goal.of(config.targetItem)) return null;
		return current == null || goal == current ? "blockspeedrun.picker.is_target" : "blockspeedrun.picker.is_next_target";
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
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) return;
		if (client.screen != null || client.isPaused()) return;
		startSetSeedRun(client, source);
	}

	/** Starts the clocks of a set seed run that is waiting for the first input or movement. */
	private static void startSetSeedRun(Minecraft client, String source) {
		if (TIMER.state() != SpeedrunTimer.State.READY || TIMER.startsOnWorldLoad()) return;
		// The item, or others, may have arrived since the last tick, before this.
		recordObtained(client.player);
		finishIfObtained(client);
		if (TIMER.state() != SpeedrunTimer.State.READY) return;
		TIMER.start(System.nanoTime());
		LOGGER.info("Run started by the first input or movement: {}", source);
	}

	/** True when the player's position changed during this tick, whatever moved them. Being teleported by the server doesn't count. */
	private static boolean hasMoved(Player player) {
		double x = player.getX() - player.xo;
		double y = player.getY() - player.yo;
		double z = player.getZ() - player.zo;
		return x * x + y * y + z * z > MIN_MOVE * MIN_MOVE;
	}

	/** Called when a key or mouse button is pressed in game (not in a menu). */
	public static void onKeyPressed(InputConstants.Key key) {
		if (TIMER.state() != SpeedrunTimer.State.READY) return;
		for (KeyMapping mapping : gameplayKeys(Minecraft.getInstance())) {
			if (mapping.key.equals(key)) {
				onPlayerInput(mapping.getName());
				return;
			}
		}
	}

	private static KeyMapping gameplayKeyDown(Minecraft client) {
		for (KeyMapping mapping : gameplayKeys(client)) {
			if (mapping.isDown() && !isToggledOn(mapping)) return mapping;
		}
		return null;
	}

	/**
	 * True for a sprint or sneak key set to Toggle: it stays down after it's let go, and the game
	 * turns it back on in the next world, so it being down isn't the player pressing anything.
	 * Pressing it still counts, through {@link #onKeyPressed}.
	 */
	private static boolean isToggledOn(KeyMapping mapping) {
		return mapping instanceof ToggleKeyMappingAccessor
				&& ((ToggleKeyMappingAccessor) mapping).blockspeedrun$needsToggle().getAsBoolean();
	}

	/** Keys that act in the world. Chat, the player list, screenshots, F3 and the like don't start a run. */
	private static List<KeyMapping> gameplayKeys(Minecraft client) {
		Options o = client.options;
		List<KeyMapping> keys = new ArrayList<>(Arrays.asList(o.keyUp, o.keyLeft, o.keyDown, o.keyRight, o.keyJump,
				o.keyShift, o.keySprint, o.keyInventory, o.keySwapHands, o.keyDrop, o.keyUse, o.keyAttack,
				o.keyPickItem));
		keys.addAll(Arrays.asList(o.keyHotbarSlots));
		return keys;
	}

	/**
	 * Called when a new singleplayer world is created. For a world made ahead of time that happens
	 * twice: in the background, which must not affect the world being played, and on the client
	 * thread once the player goes there.
	 */
	public static void onWorldCreated(String folder) {
		boolean leftEmpty = Boolean.TRUE.equals(SEED_CHOICE.get());
		SEED_CHOICE.remove();
		if (!Minecraft.getInstance().isSameThread()) {
			MADE_AHEAD.put(folder, leftEmpty);
			return;
		}
		Boolean madeAhead = MADE_AHEAD.remove(folder);
		seedLeftEmpty = madeAhead != null ? madeAhead : leftEmpty;
		worldCreatedAt = System.nanoTime();
	}

	/** Whether a world created with this in the seed box gets a set seed, not a random one. */
	public static boolean isSetSeed(String seed) {
		// This version picks a random seed for "0" too.
		return !seed.isEmpty() && !isZero(seed);
	}

	/** Called with the contents of the seed box when a world is created on the Create New World screen. */
	public static void onSeedChosen(String seed) {
		SEED_CHOICE.set(!isSetSeed(seed));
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
	public static void startRun(Minecraft client, boolean manual, boolean onWorldLoad) {
		ModConfig config = ModConfig.get();
		Goal target = config.hasTarget() ? Goal.of(config.targetItem) : null;
		if (target == null) {
			if (manual) chat(client, prefix().append(new TranslatableComponent("blockspeedrun.chat.no_target")));
			return;
		}
		boolean newSetSeedWorld = !manual && !onWorldLoad && client.hasSingleplayerServer();
		// Some were completed before the run, so it can't be for all of them. A run in progress carries on.
		if (target.isAll() && Advancements.completedCount() > 0) {
			chat(client, prefix().append(new TranslatableComponent("blockspeedrun.chat.all_needs_new_world", target.name())));
			return;
		}
		if (!newSetSeedWorld && client.player != null && isReached(client.player, target)) {
			chat(client, prefix().append(new TranslatableComponent(target.isItem() ? "blockspeedrun.chat.already_have" : "blockspeedrun.chat.already_completed", target.name())));
			TIMER.reset();
			forgetSavedRun();
			return;
		}
		recapNumber++;
		obtained.clear();
		forgetSavedRun();
		startedClean = Advancements.completedCount() == 0;
		TIMER.arm(config.targetItem, config.seedType, onWorldLoad);
		// What the player had before the run doesn't get a time.
		if (!newSetSeedWorld && client.player != null) recordObtained(client.player, 0, 0);
		startIfWorldSeen();
		BlockSpeedRunApi.items();
	}

	static String itemId(Item item) {
		return Registry.ITEM.getKey(item).toString();
	}

	public static Item targetItem(String id) {
		ResourceLocation key = ResourceLocation.tryParse(ItemIds.toGame(id));
		if (key == null) return null;
		Item item = Registry.ITEM.get(key);
		return item == Items.AIR ? null : item;
	}

	/**
	 * True when the item is anywhere in the inventory or hotbar. One still on the cursor, e.g. just
	 * taken out of a crafting result slot, doesn't count until it's put down in a slot.
	 */
	private static boolean hasItem(Player player, Item item) {
		Inventory inventory = player.inventory;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			if (inventory.getItem(i).getItem() == item) return true;
		}
		return false;
	}

	private static void announceFinish(Minecraft client, Goal goal) {
		long igt = TIMER.igtMillis();
		long rta = TIMER.rtaMillis();
		client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F));

		Component msg = prefix().append(new TranslatableComponent(goal.isItem() ? "blockspeedrun.chat.finished" : "blockspeedrun.chat.completed",
				goal.name().copy().withStyle(ChatFormatting.WHITE),
				new TextComponent(TimeFormat.format(igt)).withStyle(ChatFormatting.GREEN),
				new TextComponent(TimeFormat.format(rta)).withStyle(ChatFormatting.AQUA)));

		ApiModels.Item site = BlockSpeedRunApi.itemFor(TIMER.targetItem());
		if (site != null) {
			ApiModels.Record wr = site.records == null ? null : site.records.forSeed(TIMER.seedType());
			if (wr == null || igt < wr.timeMs) {
				msg.append(new TextComponent(" ")).append(new TranslatableComponent("blockspeedrun.chat.beats_wr")
						.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			}
			String url = BlockSpeedRunApi.submitUrl(site.id, TIMER.seedType(), igt, rta, worldSeed(client));
			msg.append(new TextComponent(" ")).append(new TranslatableComponent("blockspeedrun.chat.submit")
					.withStyle(s -> s.setColor(ChatFormatting.YELLOW).setUnderlined(true)
							.setClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url))
							.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponent(url)))));
		}
		msg.append(new TextComponent(" ")).append(new TranslatableComponent("blockspeedrun.chat.discord")
				.withStyle(s -> s.setColor(ChatFormatting.BLUE).setUnderlined(true)
						.setClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, DISCORD_URL))
						.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponent(DISCORD_URL)))));
		chat(client, msg);
	}

	/** The seed of the singleplayer world the player is in, or null on a server, which doesn't tell players its seed. */
	private static String worldSeed(Minecraft client) {
		return client.hasSingleplayerServer() ? Long.toString(client.getSingleplayerServer().getLevel(DimensionType.OVERWORLD).getSeed()) : null;
	}

	/** Puts the world's seed in chat, to copy with a click. A server doesn't tell players its seed, so there it says nothing. */
	private static void announceSeed(Minecraft client) {
		String seed = worldSeed(client);
		if (seed == null) return;
		chat(client, prefix().append(new TranslatableComponent("blockspeedrun.chat.seed", new TextComponent("[" + seed + "]")
				.withStyle(s -> s.setColor(ChatFormatting.GREEN).setUnderlined(true)
						.setClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, seed))
						.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TranslatableComponent("blockspeedrun.chat.copy_seed")))))));
	}

	static boolean isDebugScreenShown(Minecraft client) {
		return client.options.renderDebug;
	}

	/** Shows the F3 screen, like pressing F3, unless it's already on. */
	private static void showDebugScreen(Minecraft client) {
		client.options.renderDebug = true;
	}

	/**
	 * Called with each command the player sends, without the slash. Returns true for the mod's own
	 * command, which must not go to the server.
	 */
	public static boolean onCommand(String command) {
		if (!command.trim().equalsIgnoreCase(END_RUN_COMMAND)) return false;
		endCurrentRun(Minecraft.getInstance());
		return true;
	}

	/** Gives up on the run in progress and shows its recap. */
	private static void endCurrentRun(Minecraft client) {
		if (!TIMER.inProgress()) {
			chat(client, prefix().append(new TranslatableComponent("blockspeedrun.chat.no_run")));
			return;
		}
		// The item, or others, may have arrived since the last tick.
		recordObtained(client.player);
		finishIfObtained(client);
		if (!TIMER.inProgress()) return;
		Goal target = Goal.of(TIMER.targetItem());
		chat(client, prefix().append(new TranslatableComponent("blockspeedrun.chat.run_ended",
				(target == null ? new TextComponent(TIMER.targetItem()) : target.name()).copy().withStyle(ChatFormatting.WHITE),
				new TextComponent(TimeFormat.format(TIMER.igtMillis())).withStyle(ChatFormatting.GREEN),
				new TextComponent(TimeFormat.format(TIMER.rtaMillis())).withStyle(ChatFormatting.AQUA))));
		TIMER.reset();
		forgetSavedRun();
		ModConfig config = ModConfig.get();
		if (!config.recapWorldRecords && config.recapTopPlaces() == 0) {
			chat(client, prefix().append(new TranslatableComponent("blockspeedrun.chat.recap_off")));
			return;
		}
		showRecap(client, null);
	}

	/**
	 * Tells the player which items they picked up in record time during the run that just ended, once
	 * the current records have loaded. {@code finishedItem} is the id of the goal the run was for, or null if
	 * the player gave up.
	 */
	private static void showRecap(Minecraft client, String finishedItem) {
		ModConfig config = ModConfig.get();
		boolean worldRecords = config.recapWorldRecords;
		int topPlaces = config.recapTopPlaces();
		if (!worldRecords && topPlaces == 0) return;
		List<RunRecap.Pickup> pickups = new ArrayList<>(obtained.values());
		String seedType = "set".equals(TIMER.seedType()) ? "set" : "random";
		String worldSeed = worldSeed(client);
		int number = ++recapNumber;
		BlockSpeedRunApi.items().whenComplete((list, error) -> client.execute(() -> {
			// Never during another run: it would distract the player.
			if (number != recapNumber) return;
			if (error != null || !BlockSpeedRunApi.itemsLoaded()) {
				chat(client, prefix().append(new TranslatableComponent("blockspeedrun.recap.offline", config.baseUrl())));
				return;
			}
			RunRecap recap = RunRecap.of(pickups, BlockSpeedRunApi::itemFor, seedType, finishedItem, worldRecords, topPlaces);
			Component board = new TranslatableComponent("blockspeedrun.picker.seed." + seedType);
			if (!recap.worldRecords.isEmpty()) {
				chat(client, prefix().append(new TranslatableComponent("blockspeedrun.recap.world_records", board, recapItems(recap.worldRecords, seedType, worldSeed, false))));
			}
			if (!recap.firstRuns.isEmpty()) {
				chat(client, prefix().append(new TranslatableComponent("blockspeedrun.recap.first_runs", board, recapItems(recap.firstRuns, seedType, worldSeed, false))));
			}
			if (!recap.topTimes.isEmpty()) {
				chat(client, prefix().append(new TranslatableComponent("blockspeedrun.recap.top_times", topPlaces, board, recapItems(recap.topTimes, seedType, worldSeed, true))));
			}
			if (recap.isEmpty()) {
				chat(client, prefix().append(new TranslatableComponent(finishedItem == null ? "blockspeedrun.recap.nothing_ended" : "blockspeedrun.recap.nothing", board)));
			}
		}));
	}

	/** The items with their times, separated by commas. */
	private static Component recapItems(List<RunRecap.Entry> entries, String seedType, String worldSeed, boolean places) {
		Component items = new TextComponent("");
		for (RunRecap.Entry entry : entries) {
			if (entry != entries.get(0)) items.append(new TextComponent(", ").withStyle(ChatFormatting.GRAY));
			items.append(recapItem(entry, seedType, worldSeed, places));
		}
		return items;
	}

	/** One item with its time, and its place or the record it beat. Click it to submit the run. */
	private static Component recapItem(RunRecap.Entry entry, String seedType, String worldSeed, boolean places) {
		Component text = new TextComponent("");
		if (places) text.append(new TextComponent("#" + entry.place + " ").withStyle(ChatFormatting.GOLD));
		text.append(itemName(targetItem(entry.pickup.itemId)).copy().withStyle(ChatFormatting.WHITE));
		text.append(new TextComponent(" " + TimeFormat.format(entry.pickup.igtMs)).withStyle(ChatFormatting.GREEN));
		if (!places && entry.record != null) {
			text.append(new TextComponent(" ")).append(new TranslatableComponent("blockspeedrun.recap.was", entry.record.time).withStyle(ChatFormatting.GRAY));
		}
		String url = BlockSpeedRunApi.submitUrl(entry.site.id, seedType, entry.pickup.igtMs, entry.pickup.rtaMs, worldSeed);
		String hover = new TranslatableComponent("blockspeedrun.recap.times", TimeFormat.format(entry.pickup.igtMs), TimeFormat.format(entry.pickup.rtaMs)).getString()
				+ "\n" + (entry.record == null ? new TranslatableComponent("blockspeedrun.recap.no_record")
						: new TranslatableComponent("blockspeedrun.recap.record", entry.record.time, entry.record.player)).getString()
				+ "\n" + new TranslatableComponent("blockspeedrun.recap.submit").getString();
		return text.withStyle(s -> s.setClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url))
				.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponent(hover))));
	}

	public static Component itemName(Item item) {
		return new ItemStack(item).getHoverName();
	}

	private static void chat(Minecraft client, Component message) {
		client.gui.getChat().addMessage(message);
	}

	public static Component prefix() {
		return new TextComponent("[BlockSpeedRun] ").withStyle(ChatFormatting.GOLD);
	}
}
