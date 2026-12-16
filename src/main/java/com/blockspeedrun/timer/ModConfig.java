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

	/** The item to race for, e.g. "minecraft:clay_ball"; empty when none is picked. */
	public String targetItem = "";
	/** Which board to show: "random" or "set". */
	public String seedType = "random";
	/** The BlockSpeedRun website the leaderboards come from. */
	public String apiBaseUrl = "https://blockspeedrun.com";
	/** Show the timer in the top-right corner. */
	public boolean showHud = true;
	/** Show the world record under the timer while racing. */
	public boolean showWorldRecordInHud = true;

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

	public boolean hasTarget() {
		return targetItem != null && !targetItem.trim().isEmpty();
	}

	public String baseUrl() {
		String url = apiBaseUrl == null || apiBaseUrl.trim().isEmpty() ? "https://blockspeedrun.com" : apiBaseUrl.trim();
		return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
	}
}
