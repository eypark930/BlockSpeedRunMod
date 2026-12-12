package com.blockspeedrun.timer;

/**
 * The IGT and RTA clocks for one run.
 *
 * <p>RTA is wall-clock time from pressing "Create New World" (world generation included) until the
 * item is obtained. IGT starts when the player is first in the world and stops while the game is
 * paused (singleplayer pause menu, or an unfocused window with pause-on-lost-focus).
 */
public final class SpeedrunTimer {
	public enum State { IDLE, RUNNING, FINISHED }

	private State state = State.IDLE;
	private String targetItem = "";
	private String seedType = "random";

	private long rtaStart;
	private long rtaEnd;
	private long igtBanked;
	private long igtResumedAt;
	private boolean igtTicking;

	public State state() {
		return state;
	}

	public String targetItem() {
		return targetItem;
	}

	public String seedType() {
		return seedType;
	}

	public void start(String item, String seed, long rtaStartNanos) {
		long now = System.nanoTime();
		state = State.RUNNING;
		targetItem = item;
		seedType = seed;
		rtaStart = Math.min(rtaStartNanos, now);
		rtaEnd = 0;
		igtBanked = 0;
		igtResumedAt = now;
		igtTicking = true;
	}

	/** Called every client tick while running, so IGT stops while the game is paused. */
	public void setPaused(boolean paused) {
		if (state != State.RUNNING) return;
		long now = System.nanoTime();
		if (paused && igtTicking) {
			igtBanked += now - igtResumedAt;
			igtTicking = false;
		} else if (!paused && !igtTicking) {
			igtResumedAt = now;
			igtTicking = true;
		}
	}

	public void finish() {
		if (state != State.RUNNING) return;
		long now = System.nanoTime();
		if (igtTicking) igtBanked += now - igtResumedAt;
		igtTicking = false;
		rtaEnd = now;
		state = State.FINISHED;
	}

	public void reset() {
		state = State.IDLE;
		igtTicking = false;
	}

	public long rtaMillis() {
		return switch (state) {
			case IDLE -> 0;
			case RUNNING -> (System.nanoTime() - rtaStart) / 1_000_000;
			case FINISHED -> (rtaEnd - rtaStart) / 1_000_000;
		};
	}

	public long igtMillis() {
		if (state == State.IDLE) return 0;
		long nanos = igtBanked + (igtTicking ? System.nanoTime() - igtResumedAt : 0);
		return nanos / 1_000_000;
	}
}
