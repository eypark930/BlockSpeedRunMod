package com.blockspeedrun.timer;

import com.blockspeedrun.timer.api.ApiModels;
import com.blockspeedrun.timer.api.BlockSpeedRunApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import com.blockspeedrun.timer.mixin.ToastManagerAccessor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** The timer box in the top-right corner of the screen. */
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
		Item item = BlockSpeedRunClient.targetItem(targetId);
		if (item == null) return;

		Font font = mc.font;
		Component title = BlockSpeedRunClient.itemName(item);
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
		int right = g.guiWidth() - PAD;
		int left = right - width - PAD * 2;
		// Toasts (recipe unlocked, advancements...) stack in the same corner: sit below them.
		int top = PAD + ((ToastManagerAccessor) mc.getToastManager()).blockspeedrun$occupiedSlots().length() * Toast.SLOT_HEIGHT;

		g.fill(left, top, right, top + height + PAD, 0x90000000);
		if (timer.state() == SpeedrunTimer.State.FINISHED) g.renderOutline(left, top, right - left, height + PAD, DONE);

		int x = left + PAD;
		int y = top + PAD / 2;
		g.renderItem(new ItemStack(item), x, y);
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
