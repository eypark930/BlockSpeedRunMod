package com.blockspeedrun.timer.chat;

import com.blockspeedrun.timer.mixin.ChatHudAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.util.math.MathHelper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Clickable pieces of chat with tooltips, which Minecraft only has since 1.7. Chat here is plain text, so each
 * piece starts with its number, written as four color codes. They take no room and don't show, because the
 * real color comes right after.
 */
public final class ChatLinks {
	/** A clickable piece, or one with a tooltip. */
	public static final class Link {
		public final ClickEvent click;
		public final String hover;

		private Link(ClickEvent click, String hover) {
			this.click = click;
			this.hover = hover;
		}
	}

	private static final char CODE = '\u00a7';
	/** Every piece starts with this, so a piece without a link ends the one before it. */
	private static final Pattern NUMBER = Pattern.compile("\u00a7([0-9a-f])\u00a7([0-9a-f])\u00a7([0-9a-f])\u00a7([0-9a-f])\u00a7r");
	private static final int NONE = 0;
	/** More than the chat keeps. */
	private static final int MAX_LINKS = 2000;

	private static final Map<Integer, Link> LINKS = new LinkedHashMap<>();
	private static int lastNumber;

	private ChatLinks() {
	}

	/** Adds a piece of text with its style's formatting codes, and its number if it's a link. */
	static void addStyled(StringBuilder out, String piece, Style style) {
		if (style.click() == null && style.hover() == null) {
			out.append(number(NONE)).append(style.codes()).append(piece);
			return;
		}
		String start = number(register(new Link(style.click(), style.hover()))) + style.codes();
		// A line break in the chat drops the number, and it always comes after a space. So number every word.
		for (String word : piece.split("(?<= )")) out.append(start).append(word);
	}

	private static int register(Link link) {
		lastNumber = lastNumber % 0xFFFF + 1;
		LINKS.put(lastNumber, link);
		if (LINKS.size() > MAX_LINKS) LINKS.remove(LINKS.keySet().iterator().next());
		return lastNumber;
	}

	private static String number(int number) {
		StringBuilder codes = new StringBuilder();
		for (char digit : String.format("%04x", number).toCharArray()) codes.append(CODE).append(digit);
		// Style.codes() starts with the reset code that ends the number.
		return codes.toString();
	}

	/** The link at this spot of the screen while the chat is open, or null. */
	public static Link at(MinecraftClient client, int screenHeight, int mouseX, int mouseY) {
		ChatHud chat = client.inGameHud.getChatHud();
		float scale = chat.getChatScale();
		// Where the game draws the chat: the lowest line's bottom is 28 above the screen's, and lines are 9 high.
		int x = MathHelper.floor((mouseX - 2) / scale);
		int row = MathHelper.floor((screenHeight - 29 - mouseY) / scale / 9);
		if (scale <= 0 || x < 0 || row < 0 || row >= chat.getVisibleLineCount()) return null;
		List<?> lines = ((ChatHudAccessor) chat).blockspeedrun$visibleMessages();
		int index = row + ((ChatHudAccessor) chat).blockspeedrun$scrolledLines();
		return index < lines.size() ? at(client.textRenderer, ((ChatHudLine) lines.get(index)).getMessage(), x) : null;
	}

	private static Link at(TextRenderer font, String line, int x) {
		int end = font.trimToWidth(line, x).length();
		// The character under the mouse comes after any codes in front of it.
		while (end + 1 < line.length() && line.charAt(end) == CODE) end += 2;
		if (end >= line.length()) return null;
		Matcher numbers = NUMBER.matcher(line).region(0, end);
		int number = NONE;
		while (numbers.find()) number = Integer.parseInt(numbers.group(1) + numbers.group(2) + numbers.group(3) + numbers.group(4), 16);
		return LINKS.get(number);
	}
}
