package com.blockspeedrun.timer;

import com.google.gson.Gson;
import net.minecraft.advancement.Achievement;
import net.minecraft.client.MinecraftClient;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Which achievements were completed in the current world. Before 1.7 the game keeps one list for all worlds
 * together, but it still notices an achievement each time the player does what it asks for. So the mod keeps
 * a list for each world, in the world's folder.
 *
 * <p>Like in the game's own list, an achievement only counts once the one before it is completed, here in
 * this world. That way it doesn't matter what the player completed in other worlds.
 */
final class WorldAchievements {
	private static final Gson GSON = new Gson();
	private static final Set<String> completed = new LinkedHashSet<>();
	/** Whether the list has everything since the world was created. */
	private static boolean complete;
	/** Where the list is kept; null outside singleplayer, or while that isn't known yet. */
	private static Path file;

	private WorldAchievements() {
	}

	/** Forgets the last world's list. */
	static void onJoin() {
		completed.clear();
		complete = false;
		file = null;
		Advancements.setCompleted(completed);
	}

	/** Called for a world that was created just now. The file is null on a server. */
	static void startWorld(Path file) {
		complete = true;
		WorldAchievements.file = file;
		save();
	}

	/** Called for a singleplayer world the player came back to. */
	static void loadWorld(Path file) {
		if (!Files.exists(file)) return;
		try {
			String[] ids = GSON.fromJson(new String(Files.readAllBytes(file), StandardCharsets.UTF_8), String[].class);
			if (ids == null) return;
			completed.addAll(Arrays.asList(ids));
			complete = true;
			WorldAchievements.file = file;
			Advancements.setCompleted(completed);
		} catch (IOException | RuntimeException e) {
			BlockSpeedRunClient.LOGGER.warn("Could not read the achievements in {}", file, e);
		}
	}

	/** Whether nothing was completed in this world yet, as far back as it goes. */
	static boolean isClean() {
		return complete && completed.isEmpty();
	}

	/** Called when the player does what an achievement asks for. Returns whether that completes it in this world. */
	static boolean onAchieved(MinecraftClient client, Achievement achievement) {
		Achievement parent = achievement.parent;
		// In a world the mod doesn't know from the start, only the game can tell.
		if (parent != null && !(complete ? completed.contains(parent.getStringId()) : client.field_3763.method_1728(parent))) return false;
		if (!completed.add(achievement.getStringId())) return false;
		Advancements.setCompleted(completed);
		save();
		return true;
	}

	private static void save() {
		if (file == null) return;
		try {
			Files.write(file, GSON.toJson(completed).getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			BlockSpeedRunClient.LOGGER.warn("Could not save the achievements in {}", file, e);
		}
	}
}
