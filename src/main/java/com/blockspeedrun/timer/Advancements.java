package com.blockspeedrun.timer;

import com.google.gson.Gson;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The advancements players can race for in this version of Minecraft (achievements before 1.12), from
 * assets/blockspeedrun/advancements.json, and which of them are completed in the current world.
 *
 * <p>As a target, an advancement is written "advancement:" and its id, which sets it apart from an
 * item, and all of them together are {@link #ALL}.
 */
public final class Advancements {
	private static final String PREFIX = "advancement:";
	/** The target that takes every advancement in one world. */
	public static final String ALL = PREFIX + "all";

	/** One advancement, as the JSON file has it. */
	public static final class Entry {
		public String id;
		/** The website's id for it, where that is a different one. */
		public String site;
		/** Text keys of the game's own name and description. */
		public String title;
		public String description;
		/** The item whose icon it has. */
		public String icon;

		public String target() {
			return PREFIX + id;
		}
	}

	private static final class Data {
		/** The website's id for all of them together. */
		String all;
		/** The Minecraft versions with the same advancements, e.g. "1.21–1.21.5". */
		String versions;
		List<Entry> advancements;
	}

	private static final Data DATA = load();
	private static final Map<String, Entry> BY_ID = new LinkedHashMap<>();
	private static final Map<String, String> TARGET_BY_SITE_ID = new LinkedHashMap<>();
	private static Set<String> completed = Collections.emptySet();

	static {
		for (Entry entry : DATA.advancements) {
			BY_ID.put(entry.id, entry);
			TARGET_BY_SITE_ID.put(entry.site == null ? entry.id : entry.site, entry.target());
		}
		TARGET_BY_SITE_ID.put(DATA.all, ALL);
	}

	private Advancements() {
	}

	private static Data load() {
		try (InputStream in = Advancements.class.getResourceAsStream("/assets/blockspeedrun/advancements.json");
				Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
			return new Gson().fromJson(reader, Data.class);
		} catch (IOException e) {
			throw new IllegalStateException("The mod's advancements.json can't be read", e);
		}
	}

	public static Collection<Entry> entries() {
		return BY_ID.values();
	}

	public static int total() {
		return BY_ID.size();
	}

	/** The Minecraft versions whose All Advancements leaderboard this version's runs go on. */
	public static String versions() {
		return DATA.versions;
	}

	/** Whether a target is an advancement, or all of them, and not an item. */
	public static boolean isTarget(String target) {
		return target != null && target.startsWith(PREFIX);
	}

	/** The advancement a target stands for; null for {@link #ALL}, an item, or one this version doesn't have. */
	public static Entry get(String target) {
		return isTarget(target) ? BY_ID.get(target.substring(PREFIX.length())) : null;
	}

	/** The website's id for an advancement target. */
	public static String siteId(String target) {
		if (ALL.equals(target)) return DATA.all;
		Entry entry = get(target);
		return entry != null && entry.site != null ? entry.site : target.substring(PREFIX.length());
	}

	/** The target for one of the website's advancement ids, or null when this version doesn't have it. */
	public static String targetFor(String siteId) {
		return TARGET_BY_SITE_ID.get(siteId);
	}

	// ---------- The current world ----------

	/** Replaces what is completed in the current world. Ids that aren't in the list, like recipe unlocks, are ignored. */
	static void setCompleted(Collection<String> ids) {
		Set<String> known = new HashSet<>(ids);
		known.retainAll(BY_ID.keySet());
		completed = known;
	}

	public static int completedCount() {
		return completed.size();
	}

	/** Whether the target, one advancement or all of them, is completed in the current world. */
	public static boolean isCompleted(String target) {
		if (ALL.equals(target)) return completed.size() == BY_ID.size();
		Entry entry = get(target);
		return entry != null && completed.contains(entry.id);
	}
}
