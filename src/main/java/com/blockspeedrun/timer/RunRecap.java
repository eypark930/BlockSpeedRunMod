package com.blockspeedrun.timer;

import com.blockspeedrun.timer.api.ApiModels;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Which of the items picked up during a run were fast enough for their own leaderboards. Shown in
 * chat once the run is over, never during it.
 */
public final class RunRecap {
	/** When the player first had an item during a run. */
	public static final class Pickup {
		public final String itemId;
		public final long igtMs;
		public final long rtaMs;

		/** Zero times mean the player had the item before the run, so it doesn't count. */
		public Pickup(String itemId, long igtMs, long rtaMs) {
			this.itemId = itemId;
			this.igtMs = igtMs;
			this.rtaMs = rtaMs;
		}
	}

	/** An item for the recap. */
	public static final class Entry {
		public final Pickup pickup;
		public final ApiModels.Item site;
		/** The item's current world record, or null when it has no runs yet. */
		public final ApiModels.Record record;
		/** The place the time would take on the item's leaderboard. Equal times share a place, like on the site. */
		public final int place;

		private Entry(Pickup pickup, ApiModels.Item site, ApiModels.Record record, int place) {
			this.pickup = pickup;
			this.site = site;
			this.record = record;
			this.place = place;
		}
	}

	/** Items picked up faster than their world record, in the order they were picked up. */
	public final List<Entry> worldRecords = new ArrayList<>();
	/** Items nobody has submitted a run for yet, in the order they were picked up. */
	public final List<Entry> firstRuns = new ArrayList<>();
	/** The other items with a time in the top places, best place first. */
	public final List<Entry> topTimes = new ArrayList<>();

	private RunRecap() {
	}

	/**
	 * Compares the pickups with the site's leaderboards.
	 *
	 * @param site the site's entry for an item id, or null when the site doesn't list it
	 * @param finishedItem the item the run was for if it was obtained, else null. Chat already said
	 *     whether it beat the world record, so only its place in the top times is news.
	 * @param worldRecords whether to list world records by themselves; if not, they are top times too
	 * @param topPlaces how many places count as top times, 0 for none
	 */
	public static RunRecap of(Collection<Pickup> pickups, Function<String, ApiModels.Item> site, String seedType,
			String finishedItem, boolean worldRecords, int topPlaces) {
		RunRecap recap = new RunRecap();
		for (Pickup pickup : pickups) {
			if (pickup.igtMs <= 0) continue;
			ApiModels.Item item = site.apply(pickup.itemId);
			if (item == null) continue;
			ApiModels.Record record = item.records == null ? null : item.records.forSeed(seedType);
			int place = place(record, pickup.igtMs);
			Entry entry = new Entry(pickup, item, record, place);
			if (record == null || pickup.igtMs < record.timeMs) {
				if (pickup.itemId.equals(finishedItem)) continue;
				if (worldRecords) (record == null ? recap.firstRuns : recap.worldRecords).add(entry);
				else if (topPlaces > 0) recap.topTimes.add(entry);
			} else if (place > 0 && place <= topPlaces) {
				recap.topTimes.add(entry);
			}
		}
		recap.topTimes.sort(Comparator.comparingInt(entry -> entry.place));
		return recap;
	}

	public boolean isEmpty() {
		return worldRecords.isEmpty() && firstRuns.isEmpty() && topTimes.isEmpty();
	}

	/** The place a time would take on the board with this record, or 0 when the site didn't say enough to tell. */
	private static int place(ApiModels.Record record, long timeMs) {
		if (record == null || timeMs <= record.timeMs) return 1;
		if (record.topTimes == null) return 0;
		int place = 1;
		for (long time : record.topTimes) {
			if (time < timeMs) place++;
		}
		return place;
	}
}
