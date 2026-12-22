package com.blockspeedrun.timer.screen;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.Draw;
import com.blockspeedrun.timer.Game;
import com.blockspeedrun.timer.ItemIds;
import com.blockspeedrun.timer.ModConfig;
import com.blockspeedrun.timer.TimeFormat;
import com.blockspeedrun.timer.api.ApiModels;
import com.blockspeedrun.timer.api.BlockSpeedRunApi;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConfirmChatLinkScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.IdentifiableBooleanConsumer;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.item.ItemStack;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import javax.annotation.Nullable;

/**
 * Pick the item to race for. The left side is every item in the game with a search box; the right
 * side shows the selected item's world record and leaderboard from BlockSpeedRun, or the newest
 * runs submitted to the site.
 */
public class TargetPickerScreen extends Screen implements IdentifiableBooleanConsumer {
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

	// Button ids.
	private static final int FILTER = 0, SEED = 1, VIEW = 2, RACE = 3, CLEAR = 4, WEBSITE = 5, DISCORD = 6, DONE = 7, POSITION = 8,
			RECAP_RECORDS = 9, RECAP_TOP = 10;

	private enum Filter { ALL, ON_SITE, HAS_WR }

	private enum View { LEADERBOARD, NEWEST, SITE_RECENT }

	@Nullable
	private final Screen parent;
	private final List<ItemStack> allItems = new ArrayList<>();
	private List<ItemStack> shown = Collections.emptyList();

	private TextFieldWidget search;
	private ButtonWidget filterButton;
	private ButtonWidget seedButton;
	private ButtonWidget viewButton;
	private ButtonWidget positionButton;
	private ButtonWidget recapRecordsButton;
	private ButtonWidget recapTopButton;
	private ButtonWidget raceButton;
	private int searchX, searchY;

	private Filter filter = Filter.ALL;
	private View view = View.LEADERBOARD;
	private String seedType;
	@Nullable
	private ItemStack selected;
	private int gridScroll;
	private int listScroll;
	/** The last item clicked and when, to tell a double-click. */
	@Nullable
	private ItemStack lastClicked;
	private long lastClickedAt;

	@Nullable
	private volatile ApiModels.Leaderboard board;
	@Nullable
	private volatile ApiModels.RecentRuns siteRecent;
	private volatile boolean loading;
	private volatile boolean failed;
	private String requestKey = "";
	@Nullable
	private String linkToOpen;

	// Layout, computed in init().
	private int titleX;
	private int gridX, gridY, gridW, gridH, cols;
	private int panelX, panelY, panelW, panelH, listY;

	public TargetPickerScreen(@Nullable Screen parent) {
		this.parent = parent;
		ModConfig config = ModConfig.get();
		this.seedType = "set".equals(config.seedType) ? "set" : "random";
		this.selected = config.hasTarget() ? BlockSpeedRunClient.targetItem(config.targetItem) : null;
		allItems.addAll(ItemIds.all());
		BlockSpeedRunApi.items().whenComplete((list, error) -> {
			if (client != null) Game.runOnMainThread(client, this::refilter);
		});
	}

	@Override
	public void init() {
		Keyboard.enableRepeatEvents(true);
		buttons.clear();
		int margin = 8;
		int half = width / 2;
		gridX = margin;
		gridW = half - margin - 4;
		panelX = half + 4;
		panelW = width - margin - panelX;
		int top = 22;
		int bottom = height - 54;

		String previous = search == null ? "" : search.getText();
		// The box draws its border outside its own bounds.
		searchX = gridX + 1;
		searchY = top + 1;
		search = Game.textField(textRenderer, searchX, searchY, gridW - 76, 16);
		search.setMaxLength(64);
		search.setText(previous);
		search.setFocused(true);
		filterButton = button(FILTER, gridX + gridW - 70, top - 1, 70, filterLabel());

		gridY = top + 24;
		gridH = bottom - gridY - 4;
		cols = Math.max(1, gridW / CELL);

		panelY = top - 1;
		panelH = bottom - panelY - 4;
		listY = panelY + 66;
		seedButton = button(SEED, panelX + 4, panelY + 42, (panelW - 12) / 2, seedLabel());
		viewButton = button(VIEW, panelX + 8 + (panelW - 12) / 2, panelY + 42, (panelW - 12) / 2, viewLabel());

		int count = 5;
		int bw = Math.min(120, (width - margin * 2 - (count - 1) * 4) / count);
		int bx = (width - (bw * count + (count - 1) * 4)) / 2;
		int by = height - 26;
		// Above the other buttons: what chat says once a run is over.
		int rw = Math.min(182, (width - margin * 2 - 4) / 2);
		int rx = width / 2 - rw - 2;
		int ry = by - 24;
		recapRecordsButton = button(RECAP_RECORDS, rx, ry, rw, recapRecordsLabel());
		recapTopButton = button(RECAP_TOP, rx + rw + 4, ry, rw, recapTopLabel());
		// Top right, beside the title: moves the timer to the next corner of the screen.
		int pw = 104;
		int px = width - margin - pw;
		int titleWidth = textRenderer.getStringWidth(I18n.translate("blockspeedrun.picker.title"));
		// Where the title fits beside the button, it stays in the middle; otherwise it moves left.
		titleX = width / 2 + titleWidth / 2 + 4 <= px ? width / 2 : Math.max(titleWidth / 2 + 2, (px - 4) / 2);
		positionButton = button(POSITION, px, 1, pw, positionLabel());

		raceButton = button(RACE, bx, by, bw, I18n.translate("blockspeedrun.picker.race"));
		button(CLEAR, bx + (bw + 4), by, bw, I18n.translate("blockspeedrun.picker.clear"));
		button(WEBSITE, bx + (bw + 4) * 2, by, bw, I18n.translate("blockspeedrun.picker.website"));
		button(DISCORD, bx + (bw + 4) * 3, by, bw, I18n.translate("blockspeedrun.picker.discord"));
		button(DONE, bx + (bw + 4) * 4, by, bw, I18n.translate("gui.done"));

		refilter();
		reload();
	}

	@SuppressWarnings("unchecked") // 1.7.10 has a plain List here.
	private ButtonWidget button(int id, int x, int y, int w, String label) {
		ButtonWidget button = new ButtonWidget(id, x, y, w, 20, label);
		buttons.add(button);
		return button;
	}

	@Override
	protected void buttonClicked(ButtonWidget button) {
		switch (button.id) {
			case FILTER:
				filter = Filter.values()[(filter.ordinal() + 1) % Filter.values().length];
				filterButton.message = filterLabel();
				gridScroll = 0;
				refilter();
				break;
			case SEED:
				seedType = "random".equals(seedType) ? "set" : "random";
				seedButton.message = seedLabel();
				listScroll = 0;
				refilter();
				reload();
				break;
			case VIEW:
				view = view == View.LEADERBOARD ? View.NEWEST : view == View.NEWEST ? View.SITE_RECENT : View.LEADERBOARD;
				viewButton.message = viewLabel();
				listScroll = 0;
				reload();
				break;
			case RACE:
				setTarget();
				break;
			case CLEAR:
				clearTarget();
				break;
			case WEBSITE:
				openWebsite();
				break;
			case DISCORD:
				openUrl(BlockSpeedRunClient.DISCORD_URL);
				break;
			case POSITION:
				ModConfig.get().nextHudPosition();
				ModConfig.save();
				positionButton.message = positionLabel();
				break;
			case RECAP_RECORDS:
				ModConfig.get().recapWorldRecords = !ModConfig.get().recapWorldRecords;
				ModConfig.save();
				recapRecordsButton.message = recapRecordsLabel();
				break;
			case RECAP_TOP:
				ModConfig.get().nextRecapTopPlaces();
				ModConfig.save();
				recapTopButton.message = recapTopLabel();
				break;
			case DONE:
				close();
				break;
			default:
				break;
		}
	}

	// ---------- Data ----------

	private void refilter() {
		String q = search == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
		List<ItemStack> out = new ArrayList<>();
		for (ItemStack item : allItems) {
			String id = ItemIds.of(item);
			if (filter != Filter.ALL) {
				ApiModels.Item site = BlockSpeedRunApi.itemFor(id);
				if (site == null) continue;
				if (filter == Filter.HAS_WR && (site.records == null || site.records.forSeed(seedType) == null)) continue;
			}
			if (!q.isEmpty() && !id.contains(q) && !BlockSpeedRunClient.itemName(item).toLowerCase(Locale.ROOT).contains(q)) continue;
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

	private static String itemId(ItemStack item) {
		return ItemIds.of(item);
	}

	// ---------- Actions ----------

	private void select(ItemStack item) {
		selected = item;
		if (view == View.SITE_RECENT) {
			view = View.LEADERBOARD;
			viewButton.message = viewLabel();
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
		BlockSpeedRunClient.onTargetPicked(client);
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
		linkToOpen = url;
		client.setScreen(new ConfirmChatLinkScreen(this, url, 0, true));
	}

	/** The answer to "Are you sure you want to open this link?". */
	@Override
	public void confirmResult(boolean open, int id) {
		if (open && linkToOpen != null) {
			try {
				Desktop.getDesktop().browse(URI.create(linkToOpen));
			} catch (IOException | RuntimeException e) {
				BlockSpeedRunClient.LOGGER.warn("Could not open " + linkToOpen, e);
			}
		}
		linkToOpen = null;
		client.setScreen(this);
	}

	private void close() {
		ModConfig.get().seedType = seedType;
		ModConfig.save();
		client.setScreen(parent);
	}

	@Override
	public void removed() {
		Keyboard.enableRepeatEvents(false);
	}

	// ---------- Input ----------

	@Override
	public void tick() {
		search.tick();
	}

	@Override
	protected void keyPressed(char character, int key) {
		if (key == Keyboard.KEY_ESCAPE) {
			close();
		} else if (search.keyPressed(character, key)) {
			gridScroll = 0;
			refilter();
		}
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) {
		super.mouseClicked(mx, my, button);
		// The click may have opened another screen.
		if (client.currentScreen != this) return;
		Game.clickTextField(search, mx, my, button);
		// Clicking outside the search box would stop you typing in it; keep it ready.
		search.setFocused(true);
		if (button != 0) return;

		ItemStack item = itemAt(mx, my);
		if (item != null) {
			long now = MinecraftClient.getTime();
			boolean doubleClick = item == lastClicked && now - lastClickedAt < DOUBLE_CLICK_MS;
			lastClicked = item;
			lastClickedAt = now;
			select(item);
			if (doubleClick) setTarget();
			return;
		}

		int row = rowAt(mx, my);
		List<ApiModels.Run> rows = rows();
		if (row >= 0 && row < rows.size()) {
			ApiModels.Run run = rows.get(row);
			if (view == View.SITE_RECENT && run.item != null && run.item.itemId != null) {
				ItemStack picked = BlockSpeedRunClient.targetItem(run.item.itemId);
				if (picked != null) select(picked);
			} else if (run.url != null) {
				openUrl(run.url);
			}
		}
	}

	@Override
	public void handleMouse() {
		super.handleMouse();
		int scroll = Integer.signum(Mouse.getEventDWheel());
		if (scroll == 0) return;
		int x = Mouse.getEventX() * width / client.width;
		int y = height - Mouse.getEventY() * height / client.height - 1;
		if (x >= gridX && x < gridX + gridW && y >= gridY && y < gridY + gridH) {
			gridScroll = clamp(gridScroll - scroll, 0, maxGridScroll());
		} else if (x >= panelX && x < panelX + panelW && y >= listY && y < panelY + panelH) {
			listScroll = clamp(listScroll - scroll * 3, 0, maxListScroll());
		}
	}

	@Nullable
	private ItemStack itemAt(double mx, double my) {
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

		Draw.centeredText(textRenderer, I18n.translate("blockspeedrun.picker.title"), titleX, 7, WHITE);
		ItemStack hovered = drawGrid(config, mx, my);
		drawPanel(config, mx, my);
		super.render(mx, my, tickDelta);
		search.render();
		if (search.getText().isEmpty()) {
			Draw.text(textRenderer, I18n.translate("blockspeedrun.picker.search"), searchX + 8, searchY + 4, DARK, true);
		}
		if (hovered != null) {
			renderTooltip(hovered, mx, my);
			Game.endTooltip();
		}
	}

	/** Draws the item grid and returns the item under the mouse, if any. */
	@Nullable
	private ItemStack drawGrid(ModConfig config, int mx, int my) {
		Draw.fill(gridX - 2, gridY - 2, gridX + gridW + 2, gridY + gridH + 2, PANEL);
		String target = config.hasTarget() ? config.targetItem : "";
		ItemStack hovered = null;
		int first = gridScroll * cols;
		int count = visibleGridRows() * cols;
		for (int i = 0; i < count && first + i < shown.size(); i++) {
			ItemStack item = shown.get(first + i);
			int x = gridX + (i % cols) * CELL;
			int y = gridY + (i / cols) * CELL;
			String id = itemId(item);
			boolean isTarget = id.equals(target);
			if (item == selected) Draw.fill(x, y, x + CELL, y + CELL, 0x60FFFFFF);
			if (isTarget) Draw.outline(x, y, CELL, CELL, GOLD);
			Game.drawItem(item, x + 2, y + 2);
			ApiModels.Item site = BlockSpeedRunApi.itemFor(id);
			if (site != null && site.records != null && site.records.forSeed(seedType) != null) {
				Game.fillOverItems(x + CELL - 4, y + 1, x + CELL - 1, y + 4, GOLD);
			}
			if (mx >= x && mx < x + CELL && my >= y && my < y + CELL) {
				Game.fillOverItems(x, y, x + CELL, y + CELL, 0x40FFFFFF);
				hovered = item;
			}
		}
		if (shown.isEmpty()) {
			Draw.centeredText(textRenderer, I18n.translate("blockspeedrun.picker.no_items"), gridX + gridW / 2, gridY + 20, GRAY);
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
			Draw.text(textRenderer, I18n.translate("blockspeedrun.picker.site_recent"), x0 + 6, panelY + 8, GOLD, true);
			Draw.text(textRenderer, I18n.translate("blockspeedrun.picker.site_recent_hint"), x0 + 6, panelY + 22, GRAY, false);
		} else if (selected == null) {
			Draw.wrappedText(textRenderer, I18n.translate("blockspeedrun.picker.pick_hint"), x0 + 6, panelY + 8, panelW - 12, GRAY);
		} else {
			drawHeader(config, x0, x1);
		}

		// Column headings and rows.
		boolean recentView = view != View.LEADERBOARD;
		int headY = listY;
		Draw.text(textRenderer, recentView ? "" : "#", x0 + 6, headY, DARK, false);
		Draw.text(textRenderer, I18n.translate(view == View.SITE_RECENT ? "blockspeedrun.picker.col_item" : "blockspeedrun.picker.col_player"), x0 + NAME_X, headY, DARK, false);
		String timeHead = I18n.translate("blockspeedrun.picker.col_time");
		Draw.text(textRenderer, timeHead, x1 - 6 - textRenderer.getStringWidth(timeHead), headY, DARK, false);
		Draw.fill(x0 + 4, headY + ROW - 2, x1 - 4, headY + ROW - 1, 0x40FFFFFF);

		int listTop = listY + ROW + 2;
		List<ApiModels.Run> rows = rows();
		if (rows.isEmpty()) {
			String msg = status();
			if (msg != null) Draw.wrappedText(textRenderer, msg, x0 + 6, listTop + 4, panelW - 12, failed ? RED : GRAY);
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
		ItemStack item = selected;
		if (item == null) return;
		int top = panelY + 6;

		// Big icon in a box, like a hotbar slot.
		Draw.outline(x0 + 5, top - 1, 34, 34, 0xFF555555);
		Game.beginScaled(x0 + 6, top, 2.0F);
		Game.drawItem(item, 0, 0);
		Game.endScaled();

		String name = BlockSpeedRunClient.itemName(item);
		Draw.text(textRenderer, name, x0 + 44, top + 4, WHITE, true);
		String id = itemId(item);
		String label = BlockSpeedRunClient.targetLabel(id);
		// World record, top right.
		ApiModels.Leaderboard b = board;
		ApiModels.Run wr = b == null ? null : b.worldRecord;
		String by = wr == null ? "" : I18n.translate("blockspeedrun.picker.by", wr.player);
		int subMax = x1 - 6 - (wr == null ? 0 : textRenderer.getStringWidth(by) + 6) - (x0 + 44);
		String sub = label != null ? I18n.translate(label) : trim(id, subMax);
		Draw.text(textRenderer, sub, x0 + 44, top + 18, label != null ? GREEN : DARK, false);
		if (wr != null) {
			String time = TimeFormat.format(wr.timeMs);
			int right = x1 - 6;
			Draw.text(textRenderer, "WR", right - textRenderer.getStringWidth("WR"), top, GOLD, true);
			int timeW = textRenderer.getStringWidth(time) * 3 / 2;
			Game.beginScaled(right - timeW, top + 10, 1.5F);
			Draw.text(textRenderer, time, 0, 0, WHITE, true);
			Game.endScaled();
			Draw.text(textRenderer, by, right - textRenderer.getStringWidth(by), top + 25, GRAY, false);
		}
	}

	private void drawRow(ApiModels.Run run, int x0, int x1, int y) {
		String time = run.time != null ? run.time : TimeFormat.format(run.timeMs);
		int timeX = x1 - 6 - textRenderer.getStringWidth(time);
		if (view == View.LEADERBOARD) {
			int rank = run.rank == null ? 0 : run.rank;
			String label = rank == 1 ? "WR" : String.valueOf(rank);
			Draw.text(textRenderer, label, x0 + 6, y, rank == 1 ? GOLD : GRAY, false);
			Draw.text(textRenderer, trim(run.player, timeX - (x0 + NAME_X) - 6), x0 + NAME_X, y, rank == 1 ? GOLD : WHITE, false);
			Draw.text(textRenderer, time, timeX, y, rank == 1 ? GOLD : WHITE, false);
			return;
		}

		String age = ago(run.submittedAt);
		Draw.text(textRenderer, age, x0 + 6, y, DARK, false);
		String who = run.player;
		if (view == View.SITE_RECENT && run.item != null) {
			ItemStack item = run.item.itemId == null ? null : BlockSpeedRunClient.targetItem(run.item.itemId);
			String itemName = item != null ? BlockSpeedRunClient.itemName(item) : run.item.name;
			who = itemName + " - " + run.player;
		}
		Draw.text(textRenderer, trim(who, timeX - (x0 + NAME_X) - 6), x0 + NAME_X, y, WHITE, false);
		Draw.text(textRenderer, time, timeX, y, WHITE, false);
	}

	@Nullable
	private String status() {
		if (loading) return I18n.translate("blockspeedrun.picker.loading");
		if (failed) return I18n.translate("blockspeedrun.picker.offline", ModConfig.get().baseUrl());
		if (view == View.SITE_RECENT) return I18n.translate("blockspeedrun.picker.no_recent");
		if (selected == null) return null;
		if (board == null) return I18n.translate("blockspeedrun.picker.not_on_site");
		return I18n.translate("blockspeedrun.picker.no_runs");
	}

	private String trim(String s, int maxWidth) {
		if (s == null) return "";
		if (textRenderer.getStringWidth(s) <= maxWidth) return s;
		return textRenderer.trimToWidth(s, Math.max(0, maxWidth - textRenderer.getStringWidth("..."))) + "...";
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
		return I18n.translate("blockspeedrun.picker.filter." + filter.name().toLowerCase(Locale.ROOT));
	}

	private String seedLabel() {
		return I18n.translate("blockspeedrun.picker.seed." + seedType);
	}

	private String positionLabel() {
		return I18n.translate("blockspeedrun.picker.position." + ModConfig.get().hudPosition());
	}

	private String recapRecordsLabel() {
		return I18n.translate("blockspeedrun.picker.recap_records." + (ModConfig.get().recapWorldRecords ? "on" : "off"));
	}

	private String recapTopLabel() {
		return I18n.translate("blockspeedrun.picker.recap_top." + ModConfig.get().recapTopPlaces());
	}

	private String viewLabel() {
		return I18n.translate("blockspeedrun.picker.view." + view.name().toLowerCase(Locale.ROOT));
	}
}
