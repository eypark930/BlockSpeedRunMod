package com.blockspeedrun.timer;

import java.util.HashMap;
import java.util.Map;

/**
 * The website knows items by their current Minecraft ids. These are the 1.14.4 items that have
 * been renamed since, so they still find their leaderboards.
 */
public final class ItemIds {
	private static final Map<String, String> TO_SITE = new HashMap<>();
	private static final Map<String, String> TO_GAME = new HashMap<>();

	static {
		renamed("minecraft:grass", "minecraft:short_grass");
		renamed("minecraft:grass_path", "minecraft:dirt_path");
		renamed("minecraft:scute", "minecraft:turtle_scute");
		renamed("minecraft:zombie_pigman_spawn_egg", "minecraft:zombified_piglin_spawn_egg");
	}

	private ItemIds() {
	}

	private static void renamed(String game, String site) {
		TO_SITE.put(game, site);
		TO_GAME.put(site, game);
	}

	/** The website's id for a 1.14.4 item id. */
	public static String toSite(String id) {
		return TO_SITE.getOrDefault(id, id);
	}

	/** The 1.14.4 id for one of the website's item ids. */
	public static String toGame(String id) {
		return TO_GAME.getOrDefault(id, id);
	}
}
