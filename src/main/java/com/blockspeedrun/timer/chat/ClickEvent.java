package com.blockspeedrun.timer.chat;

/** What clicking a piece of chat does. */
public final class ClickEvent {
	/** Opens this in the browser, or null. */
	public final String url;
	/** Runs this command of the mod's own, with its slash, or null. */
	public final String command;

	private ClickEvent(String url, String command) {
		this.url = url;
		this.command = command;
	}

	public static ClickEvent openUrl(String url) {
		return new ClickEvent(url, null);
	}

	public static ClickEvent runCommand(String command) {
		return new ClickEvent(null, command);
	}
}
