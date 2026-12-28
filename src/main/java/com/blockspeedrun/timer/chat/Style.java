package com.blockspeedrun.timer.chat;

import net.minecraft.util.Formatting;

/** How a piece of chat looks, and what it does. Whatever isn't set comes from the text it's part of. */
public final class Style {
	private Style parent;
	private Formatting color;
	private Boolean bold;
	private Boolean underline;
	private ClickEvent click;
	private String hover;

	void setParent(Style parent) {
		this.parent = parent;
	}

	public Style setFormatting(Formatting color) {
		this.color = color;
		return this;
	}

	public Style setBold(boolean bold) {
		this.bold = bold;
		return this;
	}

	public Style setUnderline(boolean underline) {
		this.underline = underline;
		return this;
	}

	public Style setClickEvent(ClickEvent click) {
		this.click = click;
		return this;
	}

	/** The tooltip, with a line break between its lines. */
	public Style setHoverEvent(String hover) {
		this.hover = hover;
		return this;
	}

	ClickEvent click() {
		return click != null || parent == null ? click : parent.click();
	}

	String hover() {
		return hover != null || parent == null ? hover : parent.hover();
	}

	private Formatting color() {
		return color != null || parent == null ? color : parent.color();
	}

	private boolean bold() {
		return bold != null ? bold : parent != null && parent.bold();
	}

	private boolean underline() {
		return underline != null ? underline : parent != null && parent.underline();
	}

	/** The formatting codes that turn this style on, whatever was on before. */
	String codes() {
		StringBuilder codes = new StringBuilder().append(Formatting.RESET);
		if (color() != null) codes.append(color());
		if (bold()) codes.append(Formatting.BOLD);
		if (underline()) codes.append(Formatting.UNDERLINE);
		return codes.toString();
	}
}
