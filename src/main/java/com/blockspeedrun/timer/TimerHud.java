package com.blockspeedrun.timer;

import com.blockspeedrun.timer.api.ApiModels;
import com.blockspeedrun.timer.api.BlockSpeedRunApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import com.blockspeedrun.timer.mixin.ToastManagerAccessor;
import net.minecraft.network.chat.Component;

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

	private record Line(String label, String value, int color) {
	}

	public static void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		ModConfig config = ModConfig.get();
		if (!config.showHud || mc.player == null || mc.options.hideGui) return;

		SpeedrunTimer timer = BlockSpeedRunClient.TIMER;
		boolean idle = timer.state() == SpeedrunTimer.State.IDLE;
		String targetId = idle ? config.targetItem : timer.targetItem();
		if (targetId == null || targetId.isBlank()) return;
		Goal goal = Goal.of(targetId);
		if (goal == null) return;

		Font font = mc.font;
		Component title = goal.name();
		List<Line> lines = new ArrayList<>();
		if (idle) {
			lines.add(new Line("", Component.translatable("blockspeedrun.hud.waiting").getString(), DIM));
		} else {
			boolean done = timer.state() == SpeedrunTimer.State.FINISHED;
			boolean ready = timer.state() == SpeedrunTimer.State.READY;
			int color = done ? DONE : ready ? DIM : RUNNING;
			if (ready) lines.add(new Line("", Component.translatable("blockspeedrun.hud.ready").getString(), DIM));
			lines.add(new Line("IGT ", TimeFormat.format(timer.igtMillis()), color));
			lines.add(new Line("RTA ", TimeFormat.format(timer.rtaMillis()), color));
			if (goal.isAll()) lines.add(new Line(Component.translatable("blockspeedrun.hud.progress").getString() + " ", Advancements.completedCount() + "/" + Advancements.total(), color));
		}
		if (config.showWorldRecordInHud) {
			String seed = idle ? config.seedType : timer.seedType();
			ApiModels.Item site = BlockSpeedRunApi.itemFor(targetId);
			ApiModels.Record wr = site == null || site.records == null ? null : site.records.forSeed(seed);
			if (wr != null) lines.add(new Line("WR ", wr.time + " " + wr.player, GOLD));
		}

		int width = 18 + font.width(title);
		for (Line line : lines) width = Math.max(width, font.width(line.label) + font.width(line.value));
		int height = 18 + lines.size() * (font.lineHeight + 2);
		int boxWidth = width + PAD * 2;
		int boxHeight = height + PAD;
		int screenWidth = g.guiWidth();
		int screenHeight = g.guiHeight();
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
		if (onRight && !atBottom) top += ((ToastManagerAccessor) mc.getToastManager()).blockspeedrun$occupiedSlots().length() * Toast.SLOT_HEIGHT;
		// However far it's moved, keep it on the screen.
		left = Math.max(0, Math.min(left, screenWidth - boxWidth));
		top = Math.max(0, Math.min(top, screenHeight - boxHeight));
		int right = left + boxWidth;

		g.fill(left, top, right, top + height + PAD, 0x90000000);
		if (timer.state() == SpeedrunTimer.State.FINISHED) g.renderOutline(left, top, right - left, height + PAD, DONE);

		int x = left + PAD;
		int y = top + PAD / 2;
		g.renderItem(goal.icon(), x, y);
		g.drawString(font, title, x + 18, y + 4, 0xFFFFFFFF, true);
		y += 18;
		for (Line line : lines) {
			int valueWidth = font.width(line.value);
			if (!line.label.isEmpty()) g.drawString(font, line.label, x, y, LABEL, true);
			g.drawString(font, line.value, right - PAD - valueWidth, y, line.color, true);
			y += font.lineHeight + 2;
		}
	}
}
