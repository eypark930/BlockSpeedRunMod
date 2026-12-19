package com.blockspeedrun.timer;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Lighting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.world.item.ItemStack;

/** Drawing helpers shared by the timer and the item picker. */
public final class Draw {
	private Draw() {
	}

	public static void fill(int x0, int y0, int x1, int y1, int color) {
		GuiComponent.fill(x0, y0, x1, y1, color);
	}

	/** Item icons are drawn well in front of everything else; this draws in front of them. */
	public static void fillOverItems(int x0, int y0, int x1, int y1, int color) {
		GlStateManager.pushMatrix();
		GlStateManager.translatef(0, 0, 300);
		fill(x0, y0, x1, y1, color);
		GlStateManager.popMatrix();
	}

	public static void outline(int x, int y, int w, int h, int color) {
		fill(x, y, x + w, y + 1, color);
		fill(x, y + h - 1, x + w, y + h, color);
		fill(x, y + 1, x + 1, y + h - 1, color);
		fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	public static void text(Font font, String text, int x, int y, int color, boolean shadow) {
		if (shadow) font.drawShadow(text, x, y, color);
		else font.draw(text, x, y, color);
	}

	public static void centeredText(Font font, String text, int x, int y, int color) {
		text(font, text, x - font.width(text) / 2, y, color, true);
	}

	public static void wrappedText(Font font, String text, int x, int y, int width, int color) {
		for (String line : font.split(text, width)) {
			text(font, line, x, y, color, false);
			y += font.lineHeight;
		}
	}

	public static void item(ItemStack stack, int x, int y) {
		GlStateManager.enableRescaleNormal();
		Lighting.turnOnGui();
		Minecraft.getInstance().getItemRenderer().renderAndDecorateItem(stack, x, y);
		Lighting.turnOff();
		GlStateManager.disableRescaleNormal();
	}
}
