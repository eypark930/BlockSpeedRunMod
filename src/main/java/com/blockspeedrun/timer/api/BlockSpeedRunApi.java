package com.blockspeedrun.timer.api;

import com.blockspeedrun.timer.Advancements;
import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.ModConfig;
import com.google.gson.Gson;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Reads world records and leaderboards from the BlockSpeedRun website. Read-only: the mod never
 * submits runs. Results are cached for a minute so the picker doesn't refetch on every click.
 */
public final class BlockSpeedRunApi {
	private static final Gson GSON = new Gson();
	private static final long CACHE_FOR_MS = 60_000;
	private static final int CONNECT_TIMEOUT_MS = 8_000;
	private static final int READ_TIMEOUT_MS = 15_000;
	private static final int MAX_REDIRECTS = 5;
	private static final ExecutorService HTTP = Executors.newCachedThreadPool(task -> {
		Thread thread = new Thread(task, "BlockSpeedRun API");
		thread.setDaemon(true);
		return thread;
	});

	private static final class Cached<T> {
		final CompletableFuture<T> future;
		final long fetchedAt;

		Cached(CompletableFuture<T> future, long fetchedAt) {
			this.future = future;
			this.fetchedAt = fetchedAt;
		}

		boolean fresh() {
			return System.currentTimeMillis() - fetchedAt < CACHE_FOR_MS
					&& !future.isCompletedExceptionally();
		}
	}

	private static final Map<String, Cached<?>> CACHE = new ConcurrentHashMap<>();
	/** Site items keyed by the website's item id, filled by {@link #items()}. */
	private static volatile Map<String, ApiModels.Item> itemsById = Collections.emptyMap();
	/** Site advancements keyed by the website\'s advancement id. */
	private static volatile Map<String, ApiModels.Item> advancementsById = Collections.emptyMap();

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
		return itemsById.get(itemId);
	}

	public static boolean itemsLoaded() {
		return !itemsById.isEmpty();
	}

	public static CompletableFuture<ApiModels.Leaderboard> leaderboard(String itemId, String seedType) {
		String goal = Advancements.isTarget(itemId) ? "&advancement=" + enc(Advancements.siteId(itemId)) : "&item=" + enc(itemId);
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

	/** A submit link without the details of the run, to show where it leads. Any other text stays as it is. */
	public static String shortUrl(String url) {
		String page = ModConfig.get().baseUrl() + "/submit?";
		return url != null && url.startsWith(page) ? page + "..." : url;
	}

	public static void clearCache() {
		CACHE.clear();
	}

	@SuppressWarnings("unchecked")
	private static <T> CompletableFuture<T> get(String path, Class<T> type) {
		String url = ModConfig.get().baseUrl() + path;
		Cached<?> hit = CACHE.get(url);
		if (hit != null && hit.fresh()) return (CompletableFuture<T>) hit.future;

		CompletableFuture<T> future = CompletableFuture.supplyAsync(() -> {
			try {
				String body = fetch(url);
				return body == null ? null : GSON.fromJson(body, type);
			} catch (IOException e) {
				throw new CompletionException(e);
			}
		}, HTTP);
		future.whenComplete((v, e) -> {
			if (e != null) BlockSpeedRunClient.LOGGER.warn("BlockSpeedRun request failed: {}", url, e);
		});
		CACHE.put(url, new Cached<>(future, System.currentTimeMillis()));
		return future;
	}

	/** The body of the page at the url, or null when the site answers 404. */
	private static String fetch(String url) throws IOException {
		URL next = new URL(url);
		for (int i = 0; i <= MAX_REDIRECTS; i++) {
			HttpURLConnection connection = (HttpURLConnection) next.openConnection();
			try {
				connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
				connection.setReadTimeout(READ_TIMEOUT_MS);
				// Followed by hand: Java won't go from http to https by itself.
				connection.setInstanceFollowRedirects(false);
				connection.setRequestProperty("Accept", "application/json");
				connection.setRequestProperty("User-Agent", "BlockSpeedRunTimer/" + BlockSpeedRunClient.VERSION);
				int status = connection.getResponseCode();
				if (status == 404) return null;
				String location = connection.getHeaderField("Location");
				if (status >= 300 && status < 400 && location != null) {
					URL target = new URL(next, location);
					if ("https".equals(next.getProtocol()) && !"https".equals(target.getProtocol())) {
						throw new IOException("Insecure redirect from " + next + " to " + target);
					}
					next = target;
					continue;
				}
				if (status != 200) throw new IOException("HTTP " + status + " from " + url);
				try (InputStream in = connection.getInputStream()) {
					ByteArrayOutputStream out = new ByteArrayOutputStream();
					byte[] buffer = new byte[8192];
					for (int n; (n = in.read(buffer)) != -1; ) out.write(buffer, 0, n);
					return new String(out.toByteArray(), StandardCharsets.UTF_8);
				}
			} finally {
				connection.disconnect();
			}
		}
		throw new IOException("Too many redirects from " + url);
	}

	private static String enc(String s) {
		try {
			return URLEncoder.encode(s == null ? "" : s, "UTF-8");
		} catch (UnsupportedEncodingException e) {
			throw new AssertionError(e);
		}
	}
}
