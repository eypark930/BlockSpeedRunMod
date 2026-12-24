package com.blockspeedrun.timer;

import com.google.gson.Gson;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A run for every advancement, kept in its world's folder. Those take hours, so the player can leave
 * the world and carry on later: RTA goes on by the clock on the wall, IGT stops until they're back.
 */
public final class SavedRun {
	private static final Gson GSON = new Gson();

	public String target;
	public String seedType;
	/** When RTA started, in milliseconds since 1970. */
	public long startedAt;
	public long igtMs;
	/** When the player first had each item: its IGT and RTA, by item id. */
	public Map<String, long[]> obtained = new LinkedHashMap<>();

	public SavedRun() {
	}

	SavedRun(SpeedrunTimer timer, Collection<RunRecap.Pickup> pickups) {
		target = timer.targetItem();
		seedType = timer.seedType();
		startedAt = System.currentTimeMillis() - timer.rtaMillis();
		igtMs = timer.igtMillis();
		for (RunRecap.Pickup pickup : pickups) obtained.put(pickup.itemId, new long[] {pickup.igtMs, pickup.rtaMs});
	}

	/** The run saved in the file, or null if there is none that can be carried on. */
	static SavedRun load(Path file) {
		if (!Files.exists(file)) return null;
		try {
			SavedRun run = GSON.fromJson(new String(Files.readAllBytes(file), StandardCharsets.UTF_8), SavedRun.class);
			if (run == null || !Advancements.ALL.equals(run.target) || run.obtained == null) return null;
			run.obtained.values().removeIf(times -> times == null || times.length != 2);
			return run;
		} catch (IOException | RuntimeException e) {
			BlockSpeedRunClient.LOGGER.warn("Could not read the run saved in {}", file, e);
			return null;
		}
	}

	void save(Path file) {
		try {
			Files.write(file, GSON.toJson(this).getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			BlockSpeedRunClient.LOGGER.warn("Could not save the run in {}", file, e);
		}
	}

	static void delete(Path file) {
		try {
			Files.deleteIfExists(file);
		} catch (IOException e) {
			BlockSpeedRunClient.LOGGER.warn("Could not delete the run saved in {}", file, e);
		}
	}
}
