package com.blockspeedrun.timer;

/** Formats times the way the BlockSpeedRun website does: 1.315, 1:23.456, 1:02:03.004. */
public final class TimeFormat {
	private TimeFormat() {
	}

	public static String format(long ms) {
		if (ms < 0) ms = 0;
		long totalSeconds = ms / 1000;
		long millis = ms % 1000;
		long h = totalSeconds / 3600;
		long m = (totalSeconds % 3600) / 60;
		long s = totalSeconds % 60;
		if (h > 0) return String.format("%d:%02d:%02d.%03d", h, m, s, millis);
		if (m > 0) return String.format("%d:%02d.%03d", m, s, millis);
		return String.format("%d.%03d", s, millis);
	}
}
