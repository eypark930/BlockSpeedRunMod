package com.blockspeedrun.timer;

import com.blockspeedrun.timer.api.ApiModels;
import com.blockspeedrun.timer.api.BlockSpeedRunApi;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.resource.language.I18n;

import java.util.ArrayList;
import java.util.List;

/** The timer box, in the corner of the screen picked in the settings (top right unless changed). */
public final class TimerHud {
	private static final int PAD = 4;
	private static final int LABEL = 0xFFAAAAAA;
	private static final int RUNNING = 0xFFFFFFFF;
	private static final int DONE = 0xFF55FF55;
	private static final int GOLD = 0xFFFFAA00;
	private static final int DIM = 0xFF888888;

	private TimerHud() {
	}

	/** The height of one toast; they stack in slots this tall. */
	private static final int TOAST_HEIGHT = 32;

	private static final class Line {
		final String label;
		final String value;
		final int color;

		Line(String label, String value, int color) {
			this.label = label;
			this.value = value;
			this.color = color;
		}
	}

	public static void render() {
		MinecraftClient mc = MinecraftClient.getInstance();
		ModConfig config = ModConfig.get();
		if (!config.showHud || Game.player(mc) == null || mc.options.hudHidden) return;

		SpeedrunTimer timer = BlockSpeedRunClient.TIMER;
		boolean idle = timer.state() == SpeedrunTimer.State.IDLE;
		String targetId = idle ? config.targetItem : timer.targetItem();
		if (targetId == null || targetId.trim().isEmpty()) return;
		Goal goal = Goal.of(targetId);
		if (goal == null) return;

		TextRenderer font = mc.textRenderer;
		String title = goal.name();
		List<Line> lines = new ArrayList<>();
		if (idle) {
			lines.add(new Line("", I18n.translate("blockspeedrun.hud.waiting"), DIM));
		} else {
			boolean done = timer.state() == SpeedrunTimer.State.FINISHED;
			boolean ready = timer.state() == SpeedrunTimer.State.READY;
			int color = done ? DONE : ready ? DIM : RUNNING;
			if (ready) lines.add(new Line("", I18n.translate("blockspeedrun.hud.ready"), DIM));
			lines.add(new Line("IGT ", TimeFormat.format(timer.igtMillis()), color));
			lines.add(new Line("RTA ", TimeFormat.format(timer.rtaMillis()), color));
			if (goal.isAll()) lines.add(new Line(I18n.translate("blockspeedrun.hud.progress") + " ", Advancements.completedCount() + "/" + Advancements.total(), color));
		}
		if (config.showWorldRecordInHud) {
			String seed = idle ? config.seedType : timer.seedType();
			ApiModels.Item site = BlockSpeedRunApi.itemFor(targetId);
			ApiModels.Record wr = site == null || site.records == null ? null : site.records.forSeed(seed);
			if (wr != null) lines.add(new Line("WR ", wr.time + " " + wr.player, GOLD));
		}

		int width = 18 + font.getStringWidth(title);
		for (Line line : lines) width = Math.max(width, font.getStringWidth(line.label) + font.getStringWidth(line.value));
		int height = 18 + lines.size() * (font.fontHeight + 2);
		int boxWidth = width + PAD * 2;
		int boxHeight = height + PAD;
		int screenWidth = Game.window(mc).getWidth();
		int screenHeight = Game.window(mc).getHeight();
		// Finishing a run opens the F3 screen, which covers both top corners, and chat is at the bottom left.
		boolean avoidF3 = timer.state() == SpeedrunTimer.State.FINISHED && BlockSpeedRunClient.isDebugScreenShown(mc) && config.hudPosition().startsWith("top_");
		String position = avoidF3 ? "bottom_right" : config.hudPosition();
		int offsetX = avoidF3 ? 0 : config.hudOffsetX;
		int offsetY = avoidF3 ? 0 : config.hudOffsetY;
		boolean onRight = position.endsWith("_right");
		boolean atBottom = position.startsWith("bottom_");
		int left = onRight ? screenWidth - PAD - offsetX - boxWidth : PAD + offsetX;
		int top = atBottom ? screenHeight - PAD - offsetY - boxHeight : PAD + offsetY;
		// Toasts (recipe unlocked, advancements...) stack in the top-right corner: sit below them there.
		if (onRight && !atBottom) top += Game.toastSlots(mc) * TOAST_HEIGHT;
		// However far it's moved, keep it on the screen.
		left = Math.max(0, Math.min(left, screenWidth - boxWidth));
		top = Math.max(0, Math.min(top, screenHeight - boxHeight));
		int right = left + boxWidth;

		Draw.fill(left, top, right, top + height + PAD, 0x90000000);
		if (timer.state() == SpeedrunTimer.State.FINISHED) Draw.outline(left, top, right - left, height + PAD, DONE);

		int x = left + PAD;
		int y = top + PAD / 2;
		Game.drawItem(goal.icon(), x, y);
		Draw.text(font, title, x + 18, y + 4, 0xFFFFFFFF, true);
		y += 18;
		for (Line line : lines) {
			int valueWidth = font.getStringWidth(line.value);
			if (!line.label.isEmpty()) Draw.text(font, line.label, x, y, LABEL, true);
			Draw.text(font, line.value, right - PAD - valueWidth, y, line.color, true);
			y += font.fontHeight + 2;
		}
	}
}
