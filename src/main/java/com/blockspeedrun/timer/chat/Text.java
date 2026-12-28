package com.blockspeedrun.timer.chat;

import java.util.ArrayList;
import java.util.List;

/**
 * A chat message built from pieces that each have their own style. Minecraft only has these since 1.7;
 * here chat is plain text with formatting codes, and {@link ChatLinks} makes pieces of it clickable.
 */
public abstract class Text {
	private final Style style = new Style();
	private final List<Text> siblings = new ArrayList<>();

	public Style getStyle() {
		return style;
	}

	public Text append(Text text) {
		text.style.setParent(style);
		siblings.add(text);
		return this;
	}

	/** Adds this text itself, without what was appended to it. */
	abstract void addOwn(StringBuilder out, boolean formatted);

	private void add(StringBuilder out, boolean formatted) {
		addOwn(out, formatted);
		for (Text sibling : siblings) sibling.add(out, formatted);
	}

	/** Adds a piece of plain text in this text's style. */
	void addPiece(StringBuilder out, String piece, boolean formatted) {
		if (piece.isEmpty()) return;
		if (formatted) ChatLinks.addStyled(out, piece, style);
		else out.append(piece);
	}

	/** Adds a text that is part of this one, and has its style unless it has its own. */
	void addPart(StringBuilder out, Text part, boolean formatted) {
		part.style.setParent(style);
		part.add(out, formatted);
	}

	/** The message as the chat takes it. */
	public String asFormattedString() {
		StringBuilder out = new StringBuilder();
		add(out, true);
		return out.toString();
	}

	public String asUnformattedString() {
		StringBuilder out = new StringBuilder();
		add(out, false);
		return out.toString();
	}
}
