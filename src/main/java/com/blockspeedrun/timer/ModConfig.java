package com.blockspeedrun.timer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Settings saved to config/blockspeedrun.json. */
public final class ModConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("blockspeedrun.json");
	private static ModConfig instance = new ModConfig();

	/** The item to race for, e.g. "minecraft:clay_ball", or an advancement as {@link Advancements} writes it; empty when none is picked. */
	public String targetItem = "";
	/** Which board to show: "random" or "set". */
	public String seedType = "random";
	/** The BlockSpeedRun website the leaderboards come from. */
	public String apiBaseUrl = "https://blockspeedrun.com";
	/** Show the timer. */
	public boolean showHud = true;
	/** Which corner of the screen the timer sits in: "top_right", "top_left", "bottom_left" or "bottom_right". */
	public String hudPosition = "top_right";
	/** How far to move the timer from its corner towards the middle of the screen, in GUI pixels. */
	public int hudOffsetX = 0;
	public int hudOffsetY = 0;
	/** Show the world record under the timer while racing. */
	public boolean showWorldRecordInHud = true;
	/** After a run, list the other items picked up faster than their world record. */
	public boolean recapWorldRecords = true;
	/** After a run, list the items picked up with a time in the top this many: 5 or 10, or 0 for off. */
	public int recapTopPlaces = 5;
	/** The spawn for the set seed worlds the Atum mod creates, as typed: whole numbers, or empty for the world's own. */
	public String atumSpawnX = "";
	public String atumSpawnZ = "";

	public static ModConfig get() {
		return instance;
	}

	public static void load() {
		if (Files.exists(FILE)) {
			try {
				ModConfig read = GSON.fromJson(new String(Files.readAllBytes(FILE), StandardCharsets.UTF_8), ModConfig.class);
				if (read != null) instance = read;
			} catch (IOException | RuntimeException e) {
				BlockSpeedRunClient.LOGGER.warn("Could not read {}, using defaults", FILE, e);
			}
		}
		save();
	}

	public static void save() {
		try {
			Files.createDirectories(FILE.getParent());
			Files.write(FILE, GSON.toJson(instance).getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			BlockSpeedRunClient.LOGGER.warn("Could not save {}", FILE, e);
		}
	}

	/** The corners the timer can sit in, in the order the picker's button goes through them. */
	private static final String[] HUD_POSITIONS = {"top_right", "top_left", "bottom_left", "bottom_right"};

	/** The timer's corner; anything else in the file means the top-right corner. */
	public String hudPosition() {
		for (String position : HUD_POSITIONS) {
			if (position.equals(hudPosition)) return position;
		}
		return HUD_POSITIONS[0];
	}

	/** Moves the timer to the next corner. */
	public void nextHudPosition() {
		String current = hudPosition();
		for (int i = 0; i < HUD_POSITIONS.length; i++) {
			if (HUD_POSITIONS[i].equals(current)) {
				hudPosition = HUD_POSITIONS[(i + 1) % HUD_POSITIONS.length];
				return;
			}
		}
	}

	/** How many places the recap's top times go down to: 0 (off), 5 or 10, whatever number is in the file. */
	public int recapTopPlaces() {
		return recapTopPlaces <= 0 ? 0 : recapTopPlaces <= 5 ? 5 : 10;
	}

	/** Goes through off, top 5 and top 10. */
	public void nextRecapTopPlaces() {
		int current = recapTopPlaces();
		recapTopPlaces = current == 0 ? 5 : current == 5 ? 10 : 0;
	}

	public boolean hasTarget() {
		return targetItem != null && !targetItem.trim().isEmpty();
	}

	public String baseUrl() {
		String url = apiBaseUrl == null || apiBaseUrl.trim().isEmpty() ? "https://blockspeedrun.com" : apiBaseUrl.trim();
		return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
	}
}
