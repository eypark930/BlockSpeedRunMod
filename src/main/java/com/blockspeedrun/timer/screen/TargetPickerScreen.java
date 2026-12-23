package com.blockspeedrun.timer.screen;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.Goal;
import com.blockspeedrun.timer.ItemIds;
import com.blockspeedrun.timer.ModConfig;
import com.blockspeedrun.timer.TimeFormat;
import com.blockspeedrun.timer.api.ApiModels;
import com.blockspeedrun.timer.api.BlockSpeedRunApi;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Pick what to race for. The left side is every item or every advancement in the game with a search
 * box; the right side shows the selected one's world record and leaderboard from BlockSpeedRun, or the newest
 * runs submitted to the site.
 */
public class TargetPickerScreen extends Screen {
	private static final int CELL = 20;
	private static final int ROW = 12;
	/** How wide an advancement's description gets before it goes on to the next line. */
	private static final int TOOLTIP_WIDTH = 200;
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

	private final @Nullable Screen parent;
	private final List<Goal> items = new ArrayList<>();
	private List<Goal> shown = List.of();

	private EditBox search;
	private Button modeButton;
	private Button filterButton;
	private Button seedButton;
	private Button viewButton;
	private Button raceButton;
	private Button websiteButton;

	/** Whether the grid shows advancements, not items. */
	private boolean advancements;
	private Filter filter = Filter.ALL;
	private View view = View.LEADERBOARD;
	private String seedType;
	private @Nullable Goal selected;
	private int gridScroll;
	private int listScroll;
	/** The last goal clicked and when, to tell a double-click. */
	private @Nullable Goal lastClicked;
	private long lastClickedAt;
	/** The goal under the mouse this frame, for its tooltip. */
	private @Nullable Goal hovered;

	private volatile ApiModels.@Nullable Leaderboard board;
	private volatile ApiModels.@Nullable RecentRuns siteRecent;
	private volatile boolean loading;
	private volatile boolean failed;
	private String requestKey = "";

	// Layout, computed in init().
	private Component heading;
	private int titleX;
	private int gridX, gridY, gridW, gridH, cols;
	private int panelX, panelY, panelW, panelH, listY;

	public TargetPickerScreen(@Nullable Screen parent) {
		super(Component.translatable("blockspeedrun.picker.title"));
		this.parent = parent;
		ModConfig config = ModConfig.get();
		this.seedType = "set".equals(config.seedType) ? "set" : "random";
		this.selected = config.hasTarget() ? Goal.of(config.targetItem) : null;
		this.advancements = selected != null && !selected.isItem();
		for (Item item : BuiltInRegistries.ITEM) {
			if (item != Items.AIR) items.add(Goal.of(item));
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
		search = new EditBox(font, gridX, top, gridW - 74, 18, Component.translatable("blockspeedrun.picker.search"));
		search.setHint(Component.translatable("blockspeedrun.picker.search"));
		search.setMaxLength(64);
		search.setValue(previous);
		search.setResponder(text -> {
			gridScroll = 0;
			refilter();
		});
		addRenderableWidget(search);
		filterButton = addRenderableWidget(Button.builder(filterLabel(), b -> {
			filter = Filter.values()[(filter.ordinal() + 1) % Filter.values().length];
			b.setMessage(filterLabel());
			gridScroll = 0;
			refilter();
		}).bounds(gridX + gridW - 70, top - 1, 70, 20).build());

		gridY = top + 24;
		gridH = bottom - gridY - 4;
		cols = Math.max(1, gridW / CELL);

		panelY = top - 1;
		panelH = bottom - panelY - 4;
		listY = panelY + 66;
		seedButton = addRenderableWidget(Button.builder(seedLabel(), b -> {
			seedType = "random".equals(seedType) ? "set" : "random";
			b.setMessage(seedLabel());
			listScroll = 0;
			refilter();
			reload();
		}).bounds(panelX + 4, panelY + 42, (panelW - 12) / 2, 20).build());
		viewButton = addRenderableWidget(Button.builder(viewLabel(), b -> {
			view = view == View.LEADERBOARD ? View.NEWEST : view == View.NEWEST ? View.SITE_RECENT : View.LEADERBOARD;
			b.setMessage(viewLabel());
			listScroll = 0;
			reload();
		}).bounds(panelX + 8 + (panelW - 12) / 2, panelY + 42, (panelW - 12) / 2, 20).build());

		// Top right, beside the title: moves the timer to the next corner of the screen.
		int pw = 104;
		int px = width - margin - pw;
		// Top left: switches the grid between items and advancements.
		int mw = 110;
		// The title goes in the middle of the screen, or as close to it as the buttons leave room for.
		int titleLeft = margin + mw + 4;
		int titleRight = px - 4;
		heading = title;
		if (font.width(heading) > titleRight - titleLeft) heading = Component.translatable("blockspeedrun.button.menu");
		int headingWidth = font.width(heading);
		titleX = clamp(width / 2, titleLeft + headingWidth / 2, Math.max(titleLeft, titleRight - headingWidth / 2));
		modeButton = addRenderableWidget(Button.builder(modeLabel(), b -> showAdvancements(!advancements))
				.bounds(margin, 1, mw, 20).build());
		addRenderableWidget(Button.builder(positionLabel(), b -> {
			ModConfig.get().nextHudPosition();
			ModConfig.save();
			b.setMessage(positionLabel());
		}).bounds(px, 1, pw, 20).build());

		int buttons = 5;
		int bw = Math.min(120, (width - margin * 2 - (buttons - 1) * 4) / buttons);
		int bx = (width - (bw * buttons + (buttons - 1) * 4)) / 2;
		int by = height - 26;
		// Above the other buttons: what chat says once a run is over.
		int rw = Math.min(182, (width - margin * 2 - 4) / 2);
		int rx = width / 2 - rw - 2;
		int ry = by - 24;
		addRenderableWidget(Button.builder(recapRecordsLabel(), b -> {
			ModConfig.get().recapWorldRecords = !ModConfig.get().recapWorldRecords;
			ModConfig.save();
			b.setMessage(recapRecordsLabel());
		}).bounds(rx, ry, rw, 20).build());
		addRenderableWidget(Button.builder(recapTopLabel(), b -> {
			ModConfig.get().nextRecapTopPlaces();
			ModConfig.save();
			b.setMessage(recapTopLabel());
		}).bounds(rx + rw + 4, ry, rw, 20).build());
		raceButton = addRenderableWidget(Button.builder(Component.translatable("blockspeedrun.picker.race"), b -> setTarget())
				.bounds(bx, by, bw, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("blockspeedrun.picker.clear"), b -> clearTarget())
				.bounds(bx + (bw + 4), by, bw, 20).build());
		websiteButton = addRenderableWidget(Button.builder(Component.translatable("blockspeedrun.picker.website"), b -> openWebsite())
				.bounds(bx + (bw + 4) * 2, by, bw, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("blockspeedrun.picker.discord"), b -> openUrl(BlockSpeedRunClient.DISCORD_URL))
				.bounds(bx + (bw + 4) * 3, by, bw, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(bx + (bw + 4) * 4, by, bw, 20).build());

		refilter();
		reload();
		setInitialFocus(search);
	}

	// ---------- Data ----------

	private void refilter() {
		String q = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
		List<Goal> out = new ArrayList<>();
		for (Goal goal : advancements ? Goal.advancements() : items) {
			String id = goal.id;
			if (filter != Filter.ALL) {
				ApiModels.Item site = BlockSpeedRunApi.itemFor(id);
				if (site == null) continue;
				if (filter == Filter.HAS_WR && (site.records == null || site.records.forSeed(seedType) == null)) continue;
			}
			if (!q.isEmpty() && !goal.matches(q)) continue;
			out.add(goal);
		}
		shown = out;
		gridScroll = Math.min(gridScroll, maxGridScroll());
	}

	/** Fetches whatever the right-hand panel shows for the current goal, seed and view. */
	private void reload() {
		String id = selected == null ? "" : selected.id;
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
			return r == null || r.runs == null ? List.of() : r.runs;
		}
		ApiModels.Leaderboard b = board;
		if (b == null) return List.of();
		List<ApiModels.Run> runs = view == View.NEWEST ? b.recent : b.runs;
		return runs == null ? List.of() : runs;
	}

	// ---------- Actions ----------

	/** Switches the grid to advancements, or back to items. */
	private void showAdvancements(boolean show) {
		if (advancements == show) return;
		advancements = show;
		modeButton.setMessage(modeLabel());
		gridScroll = 0;
		refilter();
	}

	private void select(Goal goal) {
		selected = goal;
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
		config.targetItem = selected.id;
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
		try {
			ConfirmLinkScreen.confirmLinkNow(this, URI.create(url));
		} catch (IllegalArgumentException e) {
			BlockSpeedRunClient.LOGGER.warn("Bad link {}", url, e);
		}
	}

	@Override
	public void onClose() {
		ModConfig.get().seedType = seedType;
		ModConfig.save();
		minecraft.setScreen(parent);
	}

	// ---------- Input ----------

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (super.mouseClicked(mx, my, button)) return true;
		if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;

		Goal goal = itemAt(mx, my);
		if (goal != null) {
			long now = Util.getMillis();
			boolean doubleClick = goal == lastClicked && now - lastClickedAt < DOUBLE_CLICK_MS;
			lastClicked = goal;
			lastClickedAt = now;
			select(goal);
			if (doubleClick) setTarget();
			return true;
		}

		int row = rowAt(mx, my);
		List<ApiModels.Run> rows = rows();
		if (row >= 0 && row < rows.size()) {
			ApiModels.Run run = rows.get(row);
			Goal picked = view == View.SITE_RECENT ? Goal.of(run.item) : null;
			if (picked != null) {
				showAdvancements(!picked.isItem());
				select(picked);
			} else if (run.url != null) {
				openUrl(run.url);
			}
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (x >= gridX && x < gridX + gridW && y >= gridY && y < gridY + gridH) {
			gridScroll = clamp(gridScroll - (int) Math.signum(scrollY), 0, maxGridScroll());
			return true;
		}
		if (x >= panelX && x < panelX + panelW && y >= listY && y < panelY + panelH) {
			listScroll = clamp(listScroll - (int) Math.signum(scrollY) * 3, 0, maxListScroll());
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	private @Nullable Goal itemAt(double mx, double my) {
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
	public void render(GuiGraphics g, int mx, int my, float tickDelta) {
		raceButton.active = selected != null;
		websiteButton.active = true;
		super.render(g, mx, my, tickDelta);
		if (hovered != null) {
			if (hovered.isItem()) g.renderTooltip(font, hovered.icon(), mx, my);
			else g.renderTooltip(font, tooltip(hovered), mx, my);
		}
	}

	/** Screen.render draws the background and then the buttons; the grid and panel go in between. */
	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float tickDelta) {
		super.renderBackground(g, mx, my, tickDelta);
		ModConfig config = ModConfig.get();
		g.drawCenteredString(font, heading, titleX, 7, WHITE);
		drawGrid(g, config, mx, my);
		drawPanel(g, config, mx, my);
	}

	/** Item icons are drawn well in front of everything else; this draws in front of them. */
	private static void fillOverItems(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
		g.pose().pushPose();
		g.pose().translate(0, 0, 200);
		g.fill(x0, y0, x1, y1, color);
		g.pose().popPose();
	}

	private void drawGrid(GuiGraphics g, ModConfig config, int mx, int my) {
		g.fill(gridX - 2, gridY - 2, gridX + gridW + 2, gridY + gridH + 2, PANEL);
		String target = config.hasTarget() ? ItemIds.toGame(config.targetItem) : "";
		Goal hovered = null;
		int first = gridScroll * cols;
		int count = visibleGridRows() * cols;
		for (int i = 0; i < count && first + i < shown.size(); i++) {
			Goal goal = shown.get(first + i);
			int x = gridX + (i % cols) * CELL;
			int y = gridY + (i / cols) * CELL;
			String id = goal.id;
			boolean isTarget = id.equals(target);
			if (goal == selected) g.fill(x, y, x + CELL, y + CELL, 0x60FFFFFF);
			if (isTarget) g.renderOutline(x, y, CELL, CELL, GOLD);
			g.renderItem(goal.icon(), x + 2, y + 2);
			ApiModels.Item site = BlockSpeedRunApi.itemFor(id);
			if (site != null && site.records != null && site.records.forSeed(seedType) != null) {
				fillOverItems(g, x + CELL - 4, y + 1, x + CELL - 1, y + 4, GOLD);
			}
			if (mx >= x && mx < x + CELL && my >= y && my < y + CELL) {
				fillOverItems(g, x, y, x + CELL, y + CELL, 0x40FFFFFF);
				hovered = goal;
			}
		}
		if (shown.isEmpty()) {
			g.drawCenteredString(font, Component.translatable("blockspeedrun.picker.no_items"), gridX + gridW / 2, gridY + 20, GRAY);
		}
		int maxScroll = maxGridScroll();
		if (maxScroll > 0) {
			int barH = Math.max(10, gridH * visibleGridRows() / (visibleGridRows() + maxScroll));
			int barY = gridY + (gridH - barH) * gridScroll / maxScroll;
			g.fill(gridX + gridW, barY, gridX + gridW + 2, barY + barH, 0xFF888888);
		}
		this.hovered = hovered;
	}

	private void drawPanel(GuiGraphics g, ModConfig config, int mx, int my) {
		int x0 = panelX;
		int x1 = panelX + panelW;
		g.fill(x0, panelY, x1, panelY + panelH, PANEL);

		if (view == View.SITE_RECENT) {
			g.drawString(font, Component.translatable("blockspeedrun.picker.site_recent"), x0 + 6, panelY + 8, GOLD, true);
			g.drawString(font, Component.translatable("blockspeedrun.picker.site_recent_hint"), x0 + 6, panelY + 22, GRAY, false);
		} else if (selected == null) {
			g.drawWordWrap(font, Component.translatable("blockspeedrun.picker.pick_hint"), x0 + 6, listY, panelW - 12, GRAY);
			return;
		} else {
			drawHeader(g, config, x0, x1);
		}

		// Column headings and rows.
		boolean recentView = view != View.LEADERBOARD;
		int headY = listY;
		g.drawString(font, recentView ? "" : "#", x0 + 6, headY, DARK, false);
		g.drawString(font, Component.translatable(view == View.SITE_RECENT ? "blockspeedrun.picker.col_item" : "blockspeedrun.picker.col_player"), x0 + NAME_X, headY, DARK, false);
		Component timeHead = Component.translatable("blockspeedrun.picker.col_time");
		g.drawString(font, timeHead, x1 - 6 - font.width(timeHead), headY, DARK, false);
		g.hLine(x0 + 4, x1 - 5, headY + ROW - 2, 0x40FFFFFF);

		int listTop = listY + ROW + 2;
		List<ApiModels.Run> rows = rows();
		if (rows.isEmpty()) {
			Component msg = status();
			if (msg != null) g.drawWordWrap(font, msg, x0 + 6, listTop + 4, panelW - 12, failed ? RED : GRAY);
			return;
		}

		listScroll = clamp(listScroll, 0, maxListScroll());
		int visible = visibleListRows();
		g.enableScissor(x0, listTop, x1, panelY + panelH);
		for (int i = 0; i < visible && listScroll + i < rows.size(); i++) {
			ApiModels.Run run = rows.get(listScroll + i);
			int y = listTop + i * ROW;
			boolean hover = mx >= x0 && mx < x1 && my >= y && my < y + ROW;
			if (hover) g.fill(x0 + 2, y - 2, x1 - 2, y + ROW - 2, 0x30FFFFFF);
			drawRow(g, run, x0, x1, y);
		}
		g.disableScissor();
	}

	private void drawHeader(GuiGraphics g, ModConfig config, int x0, int x1) {
		Goal goal = selected;
		if (goal == null) return;
		int top = panelY + 6;

		// Big icon in a box, like a hotbar slot.
		g.renderOutline(x0 + 5, top - 1, 34, 34, 0xFF555555);
		g.pose().pushPose();
		g.pose().translate(x0 + 6, top, 0);
		g.pose().scale(2f, 2f, 2f);
		g.renderItem(goal.icon(), 0, 0);
		g.pose().popPose();

		String label = BlockSpeedRunClient.targetLabel(goal);
		// World record, top right.
		ApiModels.Leaderboard b = board;
		ApiModels.Run wr = b == null ? null : b.worldRecord;
		Component by = wr == null ? Component.empty() : Component.translatable("blockspeedrun.picker.by", wr.player);
		int subMax = x1 - 6 - (wr == null ? 0 : font.width(by) + 6) - (x0 + 44);
		int nameMax = x1 - 6 - (wr == null ? 0 : font.width(TimeFormat.format(wr.timeMs)) * 3 / 2 + 6) - (x0 + 44);
		g.drawString(font, trim(goal.name().getString(), nameMax), x0 + 44, top + 4, WHITE, true);
		Component sub = label != null
				? Component.translatable(label).withColor(GREEN)
				: Component.literal(trim(goal.description().getString(), subMax)).withColor(DARK);
		g.drawString(font, sub, x0 + 44, top + 18, WHITE, false);
		if (wr != null) {
			String time = TimeFormat.format(wr.timeMs);
			int right = x1 - 6;
			g.drawString(font, "WR", right - font.width("WR"), top, GOLD, true);
			g.pose().pushPose();
			int timeW = font.width(time) * 3 / 2;
			g.pose().translate(right - timeW, top + 10, 0);
			g.pose().scale(1.5f, 1.5f, 1f);
			g.drawString(font, time, 0, 0, WHITE, true);
			g.pose().popPose();
			g.drawString(font, by, right - font.width(by), top + 25, GRAY, false);
		}
	}

	private void drawRow(GuiGraphics g, ApiModels.Run run, int x0, int x1, int y) {
		String time = run.time != null ? run.time : TimeFormat.format(run.timeMs);
		int timeX = x1 - 6 - font.width(time);
		if (view == View.LEADERBOARD) {
			int rank = run.rank == null ? 0 : run.rank;
			String label = rank == 1 ? "WR" : String.valueOf(rank);
			g.drawString(font, label, x0 + 6, y, rank == 1 ? GOLD : GRAY, false);
			g.drawString(font, trim(run.player, timeX - (x0 + NAME_X) - 6), x0 + NAME_X, y, rank == 1 ? GOLD : WHITE, false);
			g.drawString(font, time, timeX, y, rank == 1 ? GOLD : WHITE, false);
			return;
		}

		String age = ago(run.submittedAt);
		g.drawString(font, age, x0 + 6, y, DARK, false);
		String who = run.player;
		if (view == View.SITE_RECENT && run.item != null) {
			Goal goal = Goal.of(run.item);
			String name = goal != null ? goal.name().getString() : run.item.name;
			who = name + " - " + run.player;
		}
		g.drawString(font, trim(who, timeX - (x0 + NAME_X) - 6), x0 + NAME_X, y, WHITE, false);
		g.drawString(font, time, timeX, y, WHITE, false);
	}

	/** An advancement's name and what to do for it. */
	private List<FormattedCharSequence> tooltip(Goal goal) {
		List<FormattedCharSequence> lines = new ArrayList<>();
		lines.add(goal.name().getVisualOrderText());
		lines.addAll(font.split(goal.description().copy().withStyle(ChatFormatting.GRAY), TOOLTIP_WIDTH));
		return lines;
	}

	private @Nullable Component status() {
		if (loading) return Component.translatable("blockspeedrun.picker.loading");
		if (failed) return Component.translatable("blockspeedrun.picker.offline", ModConfig.get().baseUrl());
		if (view == View.SITE_RECENT) return Component.translatable("blockspeedrun.picker.no_recent");
		if (selected == null) return null;
		if (board == null) return Component.translatable("blockspeedrun.picker.not_on_site");
		return Component.translatable("blockspeedrun.picker.no_runs");
	}

	private String trim(String s, int maxWidth) {
		if (s == null) return "";
		if (font.width(s) <= maxWidth) return s;
		return font.plainSubstrByWidth(s, Math.max(0, maxWidth - font.width("..."))) + "...";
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

	private Component modeLabel() {
		return Component.translatable("blockspeedrun.picker.mode." + (advancements ? "advancements" : "items"));
	}

	private Component filterLabel() {
		return Component.translatable("blockspeedrun.picker.filter." + filter.name().toLowerCase(Locale.ROOT));
	}

	private Component seedLabel() {
		return Component.translatable("blockspeedrun.picker.seed." + seedType);
	}

	private Component positionLabel() {
		return Component.translatable("blockspeedrun.picker.position." + ModConfig.get().hudPosition());
	}

	private Component recapRecordsLabel() {
		return Component.translatable("blockspeedrun.picker.recap_records." + (ModConfig.get().recapWorldRecords ? "on" : "off"));
	}

	private Component recapTopLabel() {
		return Component.translatable("blockspeedrun.picker.recap_top." + ModConfig.get().recapTopPlaces());
	}

	private Component viewLabel() {
		return Component.translatable("blockspeedrun.picker.view." + view.name().toLowerCase(Locale.ROOT));
	}
}
