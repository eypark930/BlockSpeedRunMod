package com.blockspeedrun.timer.chat;

/** Text that is the same in every language. */
public final class LiteralText extends Text {
	private final String text;

	public LiteralText(String text) {
		this.text = text;
	}

	@Override
	void addOwn(StringBuilder out, boolean formatted) {
		addPiece(out, text, formatted);
	}
}
