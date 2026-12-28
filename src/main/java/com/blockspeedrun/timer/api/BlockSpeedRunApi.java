package com.blockspeedrun.timer.api;

import com.blockspeedrun.timer.Advancements;
import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.ItemIds;
import com.blockspeedrun.timer.ModConfig;
import com.google.gson.Gson;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads world records and leaderboards from the BlockSpeedRun website. Read-only: the mod never
 * submits runs. Results are cached for a minute so the picker doesn't refetch on every click.
 */
public final class BlockSpeedRunApi {
	private static final Gson GSON = new Gson();
	private static final Duration CACHE_FOR = Duration.ofMinutes(1);
	private static final HttpClient HTTP = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(8))
			.followRedirects(HttpClient.Redirect.NORMAL)
			.version(HttpClient.Version.HTTP_1_1)
			.build();

	private record Cached<T>(CompletableFuture<T> future, long fetchedAt) {
		boolean fresh() {
			return System.currentTimeMillis() - fetchedAt < CACHE_FOR.toMillis()
					&& !future.isCompletedExceptionally();
		}
	}

	private static final Map<String, Cached<?>> CACHE = new ConcurrentHashMap<>();
	/** Site items keyed by the website's item id, filled by {@link #items()}. */
	private static volatile Map<String, ApiModels.Item> itemsById = Map.of();
	/** Site advancements keyed by the website\'s advancement id. */
	private static volatile Map<String, ApiModels.Item> advancementsById = Map.of();

	private BlockSpeedRunApi() {
	}

	/** Every item and advancement the site lists, with its world records. */
	public static CompletableFuture<ApiModels.ItemList> items() {
		return get("/api/v1/items", ApiModels.ItemList.class).thenApply(list -> {
			Map<String, ApiModels.Item> map = new HashMap<>();
			if (list != null && list.items != null) {
				for (ApiModels.Item item : list.items) {
					if (item.itemId != null) map.putIfAbsent(item.itemId, item);
				}
			}
			itemsById = map;
			Map<String, ApiModels.Item> advancements = new HashMap<>();
			if (list != null && list.advancements != null) {
				for (ApiModels.Item advancement : list.advancements) advancements.put(advancement.advancementId, advancement);
			}
			advancementsById = advancements;
			return list;
		});
	}

	/** The site's entry for an item or an {@link Advancements} target, once {@link #items()} has loaded; null otherwise. */
	public static ApiModels.Item itemFor(String itemId) {
		if (Advancements.isTarget(itemId)) return advancementsById.get(Advancements.siteId(itemId));
		return itemsById.get(ItemIds.toSite(itemId));
	}

	public static boolean itemsLoaded() {
		return !itemsById.isEmpty();
	}

	public static CompletableFuture<ApiModels.Leaderboard> leaderboard(String itemId, String seedType) {
		String goal = Advancements.isTarget(itemId) ? "&advancement=" + enc(Advancements.siteId(itemId)) : "&item=" + enc(ItemIds.toSite(itemId));
		return get("/api/v1/leaderboard?limit=100&seed=" + enc(seedType) + goal, ApiModels.Leaderboard.class);
	}

	public static CompletableFuture<ApiModels.RecentRuns> recent(String seedType) {
		return get("/api/v1/recent?limit=50&seed=" + enc(seedType), ApiModels.RecentRuns.class);
	}

	/**
	 * The page on the website where a run for this item is submitted, with the run filled in. It gets
	 * both clocks because the site knows which one the rules ask for. {@code worldSeed} is null when
	 * the player can't know it, on a server.
	 */
	public static String submitUrl(String siteItemId, String seedType, long igtMs, long rtaMs, String worldSeed) {
		return ModConfig.get().baseUrl() + "/submit?item=" + enc(siteItemId) + "&seed=" + enc(seedType)
				+ "&igt=" + igtMs + "&rta=" + rtaMs + "&version=" + enc(BlockSpeedRunClient.MINECRAFT_VERSION)
				+ (worldSeed == null ? "" : "&world=" + enc(worldSeed));
	}

	public static void clearCache() {
		CACHE.clear();
	}

	@SuppressWarnings("unchecked")
	private static <T> CompletableFuture<T> get(String path, Class<T> type) {
		String url = ModConfig.get().baseUrl() + path;
		Cached<?> hit = CACHE.get(url);
		if (hit != null && hit.fresh()) return (CompletableFuture<T>) hit.future();

		HttpRequest request = HttpRequest.newBuilder(URI.create(url))
				.timeout(Duration.ofSeconds(15))
				.header("Accept", "application/json")
				.header("User-Agent", "BlockSpeedRunTimer/" + BlockSpeedRunClient.VERSION)
				.GET()
				.build();
		CompletableFuture<T> future = HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
				.thenApply(response -> {
					if (response.statusCode() == 404) return null;
					if (response.statusCode() != 200) {
						throw new IllegalStateException("HTTP " + response.statusCode() + " from " + url);
					}
					return GSON.fromJson(response.body(), type);
				});
		future.whenComplete((v, e) -> {
			if (e != null) BlockSpeedRunClient.LOGGER.warn("BlockSpeedRun request failed: {}", url, e);
		});
		CACHE.put(url, new Cached<>(future, System.currentTimeMillis()));
		return future;
	}

	private static String enc(String s) {
		return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
	}
}
