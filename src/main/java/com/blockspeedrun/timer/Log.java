package com.blockspeedrun.timer;

import net.legacyfabric.fabric.api.logger.v1.Logger;

/** The mod's log. The game's own logger doesn't fill in {} yet in this version. */
public final class Log {
	private static final Logger LOGGER = Logger.get("BlockSpeedRun");

	Log() {
	}

	public void info(String message, Object... args) {
		LOGGER.info(fill(message, args));
	}

	/** An exception after the last {} is logged with its stack trace. */
	public void warn(String message, Object... args) {
		Object last = args.length == 0 ? null : args[args.length - 1];
		if (last instanceof Throwable) LOGGER.warn(fill(message, args), (Throwable) last);
		else LOGGER.warn(fill(message, args));
	}

	private static String fill(String message, Object... args) {
		StringBuilder out = new StringBuilder();
		int from = 0;
		for (Object arg : args) {
			int at = message.indexOf("{}", from);
			if (at < 0) break;
			out.append(message, from, at).append(arg);
			from = at + 2;
		}
		return out.append(message.substring(from)).toString();
	}
}
