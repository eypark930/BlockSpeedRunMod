package com.blockspeedrun.timer;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;

/** Drawing helpers shared by the timer and the item picker. */
public final class Draw {
	private Draw() {
	}

	public static void fill(int x0, int y0, int x1, int y1, int color) {
		DrawableHelper.fill(x0, y0, x1, y1, color);
	}

	public static void outline(int x, int y, int w, int h, int color) {
		fill(x, y, x + w, y + 1, color);
		fill(x, y + h - 1, x + w, y + h, color);
		fill(x, y + 1, x + 1, y + h - 1, color);
		fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	public static void text(TextRenderer font, String text, int x, int y, int color, boolean shadow) {
		Game.drawText(font, text, x, y, color, shadow);
	}

	public static void centeredText(TextRenderer font, String text, int x, int y, int color) {
		text(font, text, x - font.getStringWidth(text) / 2, y, color, true);
	}

	public static void wrappedText(TextRenderer font, String text, int x, int y, int width, int color) {
		for (Object line : font.wrapLines(text, width)) {
			text(font, (String) line, x, y, color, false);
			y += font.fontHeight;
		}
	}
}
