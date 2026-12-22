package com.blockspeedrun.timer.screen;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.Draw;
import com.blockspeedrun.timer.ItemIds;
import com.blockspeedrun.timer.ModConfig;
import com.blockspeedrun.timer.TimeFormat;
import com.blockspeedrun.timer.api.ApiModels;
import com.blockspeedrun.timer.api.BlockSpeedRunApi;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.Util;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;

/**
 * Pick the item to race for. The left side is every item in the game with a search box; the right
 * side shows the selected item's world record and leaderboard from BlockSpeedRun, or the newest
 * runs submitted to the site.
 */
public class TargetPickerScreen extends Screen {
	private static final int CELL = 20;
	private static final int ROW = 12;
	private static final long DOUBLE_CLICK_MS = 250;
	/** Where the player column starts: room for "WR", ranks and ages like "11mo". */
	private static final int NAME_X = 36;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GRAY = 0xFFAAAAAA;
	private static final int DARK = 0xFF777777;
	private static final int GOLD = 0xFFFFAA00;
	private static final int GREEN = 0xFF55FF55;
	private static final int RED = 0xFFFF5555;
	private static final int PANEL = 0xA0000000;

	private enum Filter { ALL, ON_SITE, HAS_WR }

	private enum View { LEADERBOARD, NEWEST, SITE_RECENT }

	@Nullable
	private final Screen parent;
	private final List<Item> allItems = new ArrayList<>();
	private List<Item> shown = Collections.emptyList();

	private EditBox search;
	private Button filterButton;
	private Button seedButton;
	private Button viewButton;
	private Button raceButton;
	private Button websiteButton;

	private Filter filter = Filter.ALL;
	private View view = View.LEADERBOARD;
	private String seedType;
	@Nullable
	private Item selected;
	private int gridScroll;
	private int listScroll;
	/** The last item clicked and when, to tell a double-click. */
	@Nullable
	private Item lastClicked;
	private long lastClickedAt;

	@Nullable
	private volatile ApiModels.Leaderboard board;
	@Nullable
	private volatile ApiModels.RecentRuns siteRecent;
	private volatile boolean loading;
	private volatile boolean failed;
	private String requestKey = "";

	// Layout, computed in init().
	private int titleX;
	private int gridX, gridY, gridW, gridH, cols;
	private int panelX, panelY, panelW, panelH, listY;

	public TargetPickerScreen(@Nullable Screen parent) {
		super(new TranslatableComponent("blockspeedrun.picker.title"));
		this.parent = parent;
		ModConfig config = ModConfig.get();
		this.seedType = "set".equals(config.seedType) ? "set" : "random";
		this.selected = config.hasTarget() ? BlockSpeedRunClient.targetItem(config.targetItem) : null;
		for (Item item : Registry.ITEM) {
			if (item != Items.AIR) allItems.add(item);
		}
		BlockSpeedRunApi.items().whenComplete((list, error) -> {
			if (minecraft != null) minecraft.execute(this::refilter);
		});
	}

	@Override
	protected void init() {
		int margin = 8;
		int half = width / 2;
		gridX = margin;
		gridW = half - margin - 4;
		panelX = half + 4;
		panelW = width - margin - panelX;
		int top = 22;
		int bottom = height - 54;

		String previous = search == null ? "" : search.getValue();
		search = new EditBox(font, gridX, top, gridW - 74, 18, I18n.get("blockspeedrun.picker.search"));
		search.setMaxLength(64);
		search.setValue(previous);
		search.setResponder(text -> {
			gridScroll = 0;
			refilter();
		});
		addButton(search);
		filterButton = addButton(new Button(gridX + gridW - 70, top - 1, 70, 20, filterLabel(), b -> {
			filter = Filter.values()[(filter.ordinal() + 1) % Filter.values().length];
			b.setMessage(filterLabel());
			gridScroll = 0;
			refilter();
		}));

		gridY = top + 24;
		gridH = bottom - gridY - 4;
		cols = Math.max(1, gridW / CELL);

		panelY = top - 1;
		panelH = bottom - panelY - 4;
		listY = panelY + 66;
		seedButton = addButton(new Button(panelX + 4, panelY + 42, (panelW - 12) / 2, 20, seedLabel(), b -> {
			seedType = "random".equals(seedType) ? "set" : "random";
			b.setMessage(seedLabel());
			listScroll = 0;
			refilter();
			reload();
		}));
		viewButton = addButton(new Button(panelX + 8 + (panelW - 12) / 2, panelY + 42, (panelW - 12) / 2, 20, viewLabel(), b -> {
			view = view == View.LEADERBOARD ? View.NEWEST : view == View.NEWEST ? View.SITE_RECENT : View.LEADERBOARD;
			b.setMessage(viewLabel());
			listScroll = 0;
			reload();
		}));

		// Top right, beside the title: moves the timer to the next corner of the screen.
		int pw = 104;
		int px = width - margin - pw;
		int titleWidth = font.width(title.getString());
		// Where the title fits beside the button, it stays in the middle; otherwise it moves left.
		titleX = width / 2 + titleWidth / 2 + 4 <= px ? width / 2 : Math.max(titleWidth / 2 + 2, (px - 4) / 2);
		addButton(new Button(px, 1, pw, 20, positionLabel(), b -> {
			ModConfig.get().nextHudPosition();
			ModConfig.save();
			b.setMessage(positionLabel());
		}));

		int buttons = 5;
		int bw = Math.min(120, (width - margin * 2 - (buttons - 1) * 4) / buttons);
		int bx = (width - (bw * buttons + (buttons - 1) * 4)) / 2;
		int by = height - 26;
		// Above the other buttons: what chat says once a run is over.
		int rw = Math.min(182, (width - margin * 2 - 4) / 2);
		int rx = width / 2 - rw - 2;
		int ry = by - 24;
		addButton(new Button(rx, ry, rw, 20, recapRecordsLabel(), b -> {
			ModConfig.get().recapWorldRecords = !ModConfig.get().recapWorldRecords;
			ModConfig.save();
			b.setMessage(recapRecordsLabel());
		}));
		addButton(new Button(rx + rw + 4, ry, rw, 20, recapTopLabel(), b -> {
			ModConfig.get().nextRecapTopPlaces();
			ModConfig.save();
			b.setMessage(recapTopLabel());
		}));
		raceButton = addButton(new Button(bx, by, bw, 20, I18n.get("blockspeedrun.picker.race"), b -> setTarget()));
		addButton(new Button(bx + (bw + 4), by, bw, 20, I18n.get("blockspeedrun.picker.clear"), b -> clearTarget()));
		websiteButton = addButton(new Button(bx + (bw + 4) * 2, by, bw, 20, I18n.get("blockspeedrun.picker.website"), b -> openWebsite()));
		addButton(new Button(bx + (bw + 4) * 3, by, bw, 20, I18n.get("blockspeedrun.picker.discord"), b -> openUrl(BlockSpeedRunClient.DISCORD_URL)));
		addButton(new Button(bx + (bw + 4) * 4, by, bw, 20, I18n.get("gui.done"), b -> onClose()));

		refilter();
		reload();
		setInitialFocus(search);
	}

	// ---------- Data ----------

	private void refilter() {
		String q = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
		List<Item> out = new ArrayList<>();
		for (Item item : allItems) {
			String id = Registry.ITEM.getKey(item).toString();
			if (filter != Filter.ALL) {
				ApiModels.Item site = BlockSpeedRunApi.itemFor(id);
				if (site == null) continue;
				if (filter == Filter.HAS_WR && (site.records == null || site.records.forSeed(seedType) == null)) continue;
			}
			if (!q.isEmpty() && !id.contains(q) && !BlockSpeedRunClient.itemName(item).getString().toLowerCase(Locale.ROOT).contains(q)) continue;
			out.add(item);
		}
		shown = out;
		gridScroll = Math.min(gridScroll, maxGridScroll());
	}

	/** Fetches whatever the right-hand panel shows for the current item, seed and view. */
	private void reload() {
		String id = selected == null ? "" : itemId(selected);
		String key = view + "|" + seedType + "|" + (view == View.SITE_RECENT ? "" : id);
		if (key.equals(requestKey)) return;
		requestKey = key;
		loading = true;
		failed = false;
		board = null;
		siteRecent = null;

		CompletableFuture<?> future;
		if (view == View.SITE_RECENT) {
			future = BlockSpeedRunApi.recent(seedType).thenAccept(r -> {
				if (key.equals(requestKey)) siteRecent = r;
			});
		} else if (selected != null) {
			future = BlockSpeedRunApi.leaderboard(id, seedType).thenAccept(b -> {
				if (key.equals(requestKey)) board = b;
			});
		} else {
			loading = false;
			return;
		}
		future.whenComplete((v, e) -> {
			if (!key.equals(requestKey)) return;
			loading = false;
			failed = e != null;
		});
	}

	private List<ApiModels.Run> rows() {
		if (view == View.SITE_RECENT) {
			ApiModels.RecentRuns r = siteRecent;
			return r == null || r.runs == null ? Collections.emptyList() : r.runs;
		}
		ApiModels.Leaderboard b = board;
		if (b == null) return Collections.emptyList();
		List<ApiModels.Run> runs = view == View.NEWEST ? b.recent : b.runs;
		return runs == null ? Collections.emptyList() : runs;
	}

	private static String itemId(Item item) {
		return Registry.ITEM.getKey(item).toString();
	}

	// ---------- Actions ----------

	private void select(Item item) {
		selected = item;
		if (view == View.SITE_RECENT) {
			view = View.LEADERBOARD;
			viewButton.setMessage(viewLabel());
		}
		listScroll = 0;
		reload();
	}

	private void setTarget() {
		if (selected == null) return;
		ModConfig config = ModConfig.get();
		config.targetItem = itemId(selected);
		config.seedType = seedType;
		ModConfig.save();
		BlockSpeedRunClient.onTargetPicked(minecraft);
	}

	private void clearTarget() {
		ModConfig config = ModConfig.get();
		config.targetItem = "";
		ModConfig.save();
	}

	private void openWebsite() {
		String url = ModConfig.get().baseUrl();
		ApiModels.Leaderboard b = board;
		if (view != View.SITE_RECENT && b != null && b.item != null && b.item.url != null) url = b.item.url;
		openUrl(url);
	}

	private void openUrl(String url) {
		minecraft.setScreen(new ConfirmLinkScreen(open -> {
			if (open) Util.getPlatform().openUri(url);
			minecraft.setScreen(this);
		}, url, true));
	}

	@Override
	public void onClose() {
		ModConfig.get().seedType = seedType;
		ModConfig.save();
		minecraft.setScreen(parent);
	}

	// ---------- Input ----------

	@Override
	public void tick() {
		search.tick();
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		boolean typing = search.isFocused();
		if (super.mouseClicked(mx, my, button)) return true;
		// Clicking outside the search box would stop you typing in it; keep it ready.
		search.setFocus(typing);
		if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;

		Item item = itemAt(mx, my);
		if (item != null) {
			long now = Util.getMillis();
			boolean doubleClick = item == lastClicked && now - lastClickedAt < DOUBLE_CLICK_MS;
			lastClicked = item;
			lastClickedAt = now;
			select(item);
			if (doubleClick) setTarget();
			return true;
		}

		int row = rowAt(mx, my);
		List<ApiModels.Run> rows = rows();
		if (row >= 0 && row < rows.size()) {
			ApiModels.Run run = rows.get(row);
			if (view == View.SITE_RECENT && run.item != null && run.item.itemId != null) {
				Item picked = BlockSpeedRunClient.targetItem(run.item.itemId);
				if (picked != null) select(picked);
			} else if (run.url != null) {
				openUrl(run.url);
			}
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scroll) {
		if (x >= gridX && x < gridX + gridW && y >= gridY && y < gridY + gridH) {
			gridScroll = clamp(gridScroll - (int) Math.signum(scroll), 0, maxGridScroll());
			return true;
		}
		if (x >= panelX && x < panelX + panelW && y >= listY && y < panelY + panelH) {
			listScroll = clamp(listScroll - (int) Math.signum(scroll) * 3, 0, maxListScroll());
			return true;
		}
		return super.mouseScrolled(x, y, scroll);
	}

	@Nullable
	private Item itemAt(double mx, double my) {
		if (mx < gridX || mx >= gridX + cols * CELL || my < gridY || my >= gridY + gridH) return null;
		int col = (int) (mx - gridX) / CELL;
		int row = (int) (my - gridY) / CELL + gridScroll;
		int index = row * cols + col;
		return index >= 0 && index < shown.size() ? shown.get(index) : null;
	}

	private int rowAt(double mx, double my) {
		int listTop = listY + ROW + 2;
		if (mx < panelX || mx >= panelX + panelW || my < listTop || my >= panelY + panelH) return -1;
		return (int) (my - listTop) / ROW + listScroll;
	}

	private int visibleGridRows() {
		return Math.max(1, gridH / CELL);
	}

	private int maxGridScroll() {
		int rows = (shown.size() + cols - 1) / Math.max(1, cols);
		return Math.max(0, rows - visibleGridRows());
	}

	private int visibleListRows() {
		return Math.max(1, (panelY + panelH - (listY + ROW + 2)) / ROW);
	}

	private int maxListScroll() {
		return Math.max(0, rows().size() - visibleListRows());
	}

	private static int clamp(int v, int min, int max) {
		return Math.max(min, Math.min(max, v));
	}

	// ---------- Drawing ----------

	@Override
	public void render(int mx, int my, float tickDelta) {
		renderBackground();
		ModConfig config = ModConfig.get();
		raceButton.active = selected != null;
		websiteButton.active = true;

		Draw.centeredText(font, title.getString(), titleX, 7, WHITE);
		Item hovered = drawGrid(config, mx, my);
		drawPanel(config, mx, my);
		super.render(mx, my, tickDelta);
		if (search.getValue().isEmpty() && !search.isFocused()) {
			Draw.text(font, search.getMessage(), search.x + 4, search.y + 5, DARK, true);
		}
		if (hovered != null) renderTooltip(new ItemStack(hovered), mx, my);
	}

	/** Draws the item grid and returns the item under the mouse, if any. */
	@Nullable
	private Item drawGrid(ModConfig config, int mx, int my) {
		Draw.fill(gridX - 2, gridY - 2, gridX + gridW + 2, gridY + gridH + 2, PANEL);
		String target = config.hasTarget() ? ItemIds.toGame(config.targetItem) : "";
		Item hovered = null;
		int first = gridScroll * cols;
		int count = visibleGridRows() * cols;
		for (int i = 0; i < count && first + i < shown.size(); i++) {
			Item item = shown.get(first + i);
			int x = gridX + (i % cols) * CELL;
			int y = gridY + (i / cols) * CELL;
			String id = itemId(item);
			boolean isTarget = id.equals(target);
			if (item == selected) Draw.fill(x, y, x + CELL, y + CELL, 0x60FFFFFF);
			if (isTarget) Draw.outline(x, y, CELL, CELL, GOLD);
			Draw.item(new ItemStack(item), x + 2, y + 2);
			ApiModels.Item site = BlockSpeedRunApi.itemFor(id);
			if (site != null && site.records != null && site.records.forSeed(seedType) != null) {
				Draw.fillOverItems(x + CELL - 4, y + 1, x + CELL - 1, y + 4, GOLD);
			}
			if (mx >= x && mx < x + CELL && my >= y && my < y + CELL) {
				Draw.fillOverItems(x, y, x + CELL, y + CELL, 0x40FFFFFF);
				hovered = item;
			}
		}
		if (shown.isEmpty()) {
			Draw.centeredText(font, I18n.get("blockspeedrun.picker.no_items"), gridX + gridW / 2, gridY + 20, GRAY);
		}
		int maxScroll = maxGridScroll();
		if (maxScroll > 0) {
			int barH = Math.max(10, gridH * visibleGridRows() / (visibleGridRows() + maxScroll));
			int barY = gridY + (gridH - barH) * gridScroll / maxScroll;
			Draw.fill(gridX + gridW, barY, gridX + gridW + 2, barY + barH, 0xFF888888);
		}
		return hovered;
	}

	private void drawPanel(ModConfig config, int mx, int my) {
		int x0 = panelX;
		int x1 = panelX + panelW;
		Draw.fill(x0, panelY, x1, panelY + panelH, PANEL);

		if (view == View.SITE_RECENT) {
			Draw.text(font, I18n.get("blockspeedrun.picker.site_recent"), x0 + 6, panelY + 8, GOLD, true);
			Draw.text(font, I18n.get("blockspeedrun.picker.site_recent_hint"), x0 + 6, panelY + 22, GRAY, false);
		} else if (selected == null) {
			Draw.wrappedText(font, I18n.get("blockspeedrun.picker.pick_hint"), x0 + 6, panelY + 8, panelW - 12, GRAY);
		} else {
			drawHeader(config, x0, x1);
		}

		// Column headings and rows.
		boolean recentView = view != View.LEADERBOARD;
		int headY = listY;
		Draw.text(font, recentView ? "" : "#", x0 + 6, headY, DARK, false);
		Draw.text(font, I18n.get(view == View.SITE_RECENT ? "blockspeedrun.picker.col_item" : "blockspeedrun.picker.col_player"), x0 + NAME_X, headY, DARK, false);
		String timeHead = I18n.get("blockspeedrun.picker.col_time");
		Draw.text(font, timeHead, x1 - 6 - font.width(timeHead), headY, DARK, false);
		hLine(x0 + 4, x1 - 5, headY + ROW - 2, 0x40FFFFFF);

		int listTop = listY + ROW + 2;
		List<ApiModels.Run> rows = rows();
		if (rows.isEmpty()) {
			String msg = status();
			if (msg != null) Draw.wrappedText(font, msg, x0 + 6, listTop + 4, panelW - 12, failed ? RED : GRAY);
			return;
		}

		listScroll = clamp(listScroll, 0, maxListScroll());
		int visible = visibleListRows();
		for (int i = 0; i < visible && listScroll + i < rows.size(); i++) {
			ApiModels.Run run = rows.get(listScroll + i);
			int y = listTop + i * ROW;
			boolean hover = mx >= x0 && mx < x1 && my >= y && my < y + ROW;
			if (hover) Draw.fill(x0 + 2, y - 2, x1 - 2, y + ROW - 2, 0x30FFFFFF);
			drawRow(run, x0, x1, y);
		}
	}

	private void drawHeader(ModConfig config, int x0, int x1) {
		Item item = selected;
		if (item == null) return;
		int top = panelY + 6;

		// Big icon in a box, like a hotbar slot.
		Draw.outline(x0 + 5, top - 1, 34, 34, 0xFF555555);
		GlStateManager.pushMatrix();
		GlStateManager.translatef(x0 + 6, top, 0);
		GlStateManager.scalef(2f, 2f, 2f);
		Draw.item(new ItemStack(item), 0, 0);
		GlStateManager.popMatrix();

		String name = BlockSpeedRunClient.itemName(item).getString();
		Draw.text(font, name, x0 + 44, top + 4, WHITE, true);
		String id = itemId(item);
		String label = BlockSpeedRunClient.targetLabel(item);
		// World record, top right.
		ApiModels.Leaderboard b = board;
		ApiModels.Run wr = b == null ? null : b.worldRecord;
		String by = wr == null ? "" : I18n.get("blockspeedrun.picker.by", wr.player);
		int subMax = x1 - 6 - (wr == null ? 0 : font.width(by) + 6) - (x0 + 44);
		String sub = label != null ? I18n.get(label) : trim(id, subMax);
		Draw.text(font, sub, x0 + 44, top + 18, label != null ? GREEN : DARK, false);
		if (wr != null) {
			String time = TimeFormat.format(wr.timeMs);
			int right = x1 - 6;
			Draw.text(font, "WR", right - font.width("WR"), top, GOLD, true);
			GlStateManager.pushMatrix();
			int timeW = font.width(time) * 3 / 2;
			GlStateManager.translatef(right - timeW, top + 10, 0);
			GlStateManager.scalef(1.5f, 1.5f, 1f);
			Draw.text(font, time, 0, 0, WHITE, true);
			GlStateManager.popMatrix();
			Draw.text(font, by, right - font.width(by), top + 25, GRAY, false);
		}
	}

	private void drawRow(ApiModels.Run run, int x0, int x1, int y) {
		String time = run.time != null ? run.time : TimeFormat.format(run.timeMs);
		int timeX = x1 - 6 - font.width(time);
		if (view == View.LEADERBOARD) {
			int rank = run.rank == null ? 0 : run.rank;
			String label = rank == 1 ? "WR" : String.valueOf(rank);
			Draw.text(font, label, x0 + 6, y, rank == 1 ? GOLD : GRAY, false);
			Draw.text(font, trim(run.player, timeX - (x0 + NAME_X) - 6), x0 + NAME_X, y, rank == 1 ? GOLD : WHITE, false);
			Draw.text(font, time, timeX, y, rank == 1 ? GOLD : WHITE, false);
			return;
		}

		String age = ago(run.submittedAt);
		Draw.text(font, age, x0 + 6, y, DARK, false);
		String who = run.player;
		if (view == View.SITE_RECENT && run.item != null) {
			Item item = run.item.itemId == null ? null : BlockSpeedRunClient.targetItem(run.item.itemId);
			String itemName = item != null ? BlockSpeedRunClient.itemName(item).getString() : run.item.name;
			who = itemName + " - " + run.player;
		}
		Draw.text(font, trim(who, timeX - (x0 + NAME_X) - 6), x0 + NAME_X, y, WHITE, false);
		Draw.text(font, time, timeX, y, WHITE, false);
	}

	@Nullable
	private String status() {
		if (loading) return I18n.get("blockspeedrun.picker.loading");
		if (failed) return I18n.get("blockspeedrun.picker.offline", ModConfig.get().baseUrl());
		if (view == View.SITE_RECENT) return I18n.get("blockspeedrun.picker.no_recent");
		if (selected == null) return null;
		if (board == null) return I18n.get("blockspeedrun.picker.not_on_site");
		return I18n.get("blockspeedrun.picker.no_runs");
	}

	private String trim(String s, int maxWidth) {
		if (s == null) return "";
		if (font.width(s) <= maxWidth) return s;
		return font.substrByWidth(s, Math.max(0, maxWidth - font.width("..."))) + "...";
	}

	private static String ago(long epochMs) {
		long s = Math.max(0, (System.currentTimeMillis() - epochMs) / 1000);
		if (s < 60) return s + "s";
		if (s < 3600) return s / 60 + "m";
		if (s < 86400) return s / 3600 + "h";
		if (s < 86400L * 30) return s / 86400 + "d";
		if (s < 86400L * 365) return s / (86400L * 30) + "mo";
		return s / (86400L * 365) + "y";
	}

	private String filterLabel() {
		return I18n.get("blockspeedrun.picker.filter." + filter.name().toLowerCase(Locale.ROOT));
	}

	private String seedLabel() {
		return I18n.get("blockspeedrun.picker.seed." + seedType);
	}

	private String positionLabel() {
		return I18n.get("blockspeedrun.picker.position." + ModConfig.get().hudPosition());
	}

	private String recapRecordsLabel() {
		return I18n.get("blockspeedrun.picker.recap_records." + (ModConfig.get().recapWorldRecords ? "on" : "off"));
	}

	private String recapTopLabel() {
		return I18n.get("blockspeedrun.picker.recap_top." + ModConfig.get().recapTopPlaces());
	}

	private String viewLabel() {
		return I18n.get("blockspeedrun.picker.view." + view.name().toLowerCase(Locale.ROOT));
	}
}
