package com.blockspeedrun.timer.api;

import java.util.List;

/** JSON shapes served by the website's /api/v1 endpoints. */
public final class ApiModels {
	private ApiModels() {
	}

	public static final class Run {
		public String id;
		public Integer rank;
		public String player;
		public long timeMs;
		public String time;
		public String seedType;
		public String minecraftVersion;
		public long submittedAt;
		public String url;
		/** Only set on /api/v1/recent. */
		public ItemRef item;
	}

	public static final class ItemRef {
		public String id;
		public String name;
		/** Null for an advancement. */
		public String itemId;
		/** The website's id for an advancement; null for an item. */
		public String advancementId;
		public String category;
		public String url;
	}

	public static final class Record {
		public long timeMs;
		public String time;
		public String player;
		public int runs;
		/** The board's ten best times, fastest first. Null from a site that doesn't send them yet. */
		public List<Long> topTimes;
	}

	public static final class Records {
		public Record random;
		public Record set;

		public Record forSeed(String seedType) {
			return "set".equals(seedType) ? set : random;
		}
	}

	public static final class Item {
		public String id;
		public String name;
		/** Null for an advancement. */
		public String itemId;
		/** The website's id for an advancement; null for an item. */
		public String advancementId;
		public String category;
		public String url;
		public Records records;
	}

	public static final class ItemList {
		public List<Item> items;
		/** Null from a site that doesn't have them yet. */
		public List<Item> advancements;
	}

	public static final class Leaderboard {
		public ItemRef item;
		public String seedType;
		public int total;
		public Run worldRecord;
		public List<Run> runs;
		public List<Run> recent;
	}

	public static final class RecentRuns {
		public List<Run> runs;
	}
}
