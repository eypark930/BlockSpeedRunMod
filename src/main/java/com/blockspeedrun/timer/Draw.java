package com.blockspeedrun.timer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** Drawing helpers shared by the timer and the item picker. */
public final class Draw {
	private Draw() {
	}

	public static void fill(PoseStack pose, int x0, int y0, int x1, int y1, int color) {
		GuiComponent.fill(pose, x0, y0, x1, y1, color);
	}

	/** Item icons are drawn well in front of everything else; this draws in front of them. */
	public static void fillOverItems(PoseStack pose, int x0, int y0, int x1, int y1, int color) {
		pose.pushPose();
		pose.translate(0, 0, 300);
		fill(pose, x0, y0, x1, y1, color);
		pose.popPose();
	}

	public static void outline(PoseStack pose, int x, int y, int w, int h, int color) {
		fill(pose, x, y, x + w, y + 1, color);
		fill(pose, x, y + h - 1, x + w, y + h, color);
		fill(pose, x, y + 1, x + 1, y + h - 1, color);
		fill(pose, x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	public static void text(PoseStack pose, Font font, String text, int x, int y, int color, boolean shadow) {
		if (shadow) font.drawShadow(pose, text, x, y, color);
		else font.draw(pose, text, x, y, color);
	}

	public static void text(PoseStack pose, Font font, Component text, int x, int y, int color, boolean shadow) {
		if (shadow) font.drawShadow(pose, text, x, y, color);
		else font.draw(pose, text, x, y, color);
	}

	public static void centeredText(PoseStack pose, Font font, Component text, int x, int y, int color) {
		text(pose, font, text, x - font.width(text) / 2, y, color, true);
	}

	public static void wrappedText(PoseStack pose, Font font, FormattedText text, int x, int y, int width, int color) {
		for (FormattedCharSequence line : font.split(text, width)) {
			font.draw(pose, line, x, y, color);
			y += font.lineHeight;
		}
	}

	public static void item(ItemStack stack, int x, int y) {
		Minecraft.getInstance().getItemRenderer().renderAndDecorateItem(stack, x, y);
	}
}
