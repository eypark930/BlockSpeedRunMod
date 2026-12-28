package com.blockspeedrun.timer.chat;

import net.minecraft.client.resource.language.I18n;

/** Text from the language file. Each %s in it is one of the arguments, which can be texts with a style of their own. */
public final class TranslatableText extends Text {
	private static final String ARGUMENT = "%s";

	private final String key;
	private final Object[] args;

	public TranslatableText(String key, Object... args) {
		this.key = key;
		this.args = args;
	}

	@Override
	void addOwn(StringBuilder out, boolean formatted) {
		// Filling in each %s with itself gives the line as it's written in the language file.
		Object[] placeholders = new Object[args.length];
		java.util.Arrays.fill(placeholders, ARGUMENT);
		String line = I18n.translate(key, placeholders);
		int from = 0;
		for (Object arg : args) {
			int at = line.indexOf(ARGUMENT, from);
			if (at < 0) break;
			addPiece(out, line.substring(from, at), formatted);
			if (arg instanceof Text) addPart(out, (Text) arg, formatted);
			else addPiece(out, String.valueOf(arg), formatted);
			from = at + ARGUMENT.length();
		}
		addPiece(out, line.substring(from), formatted);
	}
}
