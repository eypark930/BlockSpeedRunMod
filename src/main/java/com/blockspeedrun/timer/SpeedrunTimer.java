package com.blockspeedrun.timer;

/**
 * The IGT and RTA clocks for one run.
 *
 * <p>Joining a new world arms the timer ({@link State#READY}); both clocks then start together:
 * when the world comes into view for a random seed, or on the player's first input or movement
 * in the world for a set seed. A set seed run can also end before that, with the shortest time there is,
 * {@link #MIN_NANOS}. RTA is wall-clock time from then until the item is obtained or the advancement completed. IGT is the same but
 * stops while the game is paused (singleplayer pause menu, or an unfocused window with
 * pause-on-lost-focus).
 */
public final class SpeedrunTimer {
	public enum State { IDLE, READY, RUNNING, FINISHED }

	/** The shortest time a run can have: 0.001. */
	private static final long MIN_NANOS = 1_000_000;

	private State state = State.IDLE;
	private String targetItem = "";
	private String seedType = "random";
	private boolean startsOnWorldLoad;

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

	/** True when the armed run starts as the world comes into view, false when it waits for the first input or movement. */
	public boolean startsOnWorldLoad() {
		return startsOnWorldLoad;
	}

	/** Arms a run for the item: the clocks stay at zero until {@link #start}. */
	public void arm(String item, String seed, boolean onWorldLoad) {
		state = State.READY;
		targetItem = item;
		seedType = seed;
		startsOnWorldLoad = onWorldLoad;
		rtaStart = 0;
		rtaEnd = 0;
		igtBanked = 0;
		igtTicking = false;
	}

	/** True from when a run is armed until it ends. */
	public boolean inProgress() {
		return state == State.READY || state == State.RUNNING;
	}

	/** Switches the run in progress to another item. The clocks carry on. */
	public void retarget(String item, String seed) {
		if (!inProgress()) return;
		targetItem = item;
		seedType = seed;
	}

	/**
	 * Carries on a run that was left earlier, with what the clocks should say by now. IGT stands
	 * still until {@link #setPaused} is told the game isn't paused.
	 */
	public void resume(String target, String seed, long rtaMillis, long igtMillis) {
		arm(target, seed, false);
		state = State.RUNNING;
		rtaStart = System.nanoTime() - rtaMillis * 1_000_000;
		igtBanked = igtMillis * 1_000_000;
	}

	/** Starts both clocks as of the given System.nanoTime(), if the timer is armed. */
	public void start(long at) {
		if (state != State.READY) return;
		state = State.RUNNING;
		rtaStart = at;
		igtResumedAt = at;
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

	/** True while obtaining the item ends the run: a set seed run doesn't have to be started first. */
	public boolean canFinish() {
		return state == State.RUNNING || (state == State.READY && !startsOnWorldLoad);
	}

	/** Stops both clocks. A run that wasn't started yet, or only just now, takes {@link #MIN_NANOS}. */
	public void finish() {
		if (!canFinish()) return;
		long now = System.nanoTime();
		start(now);
		if (igtTicking) igtBanked += now - igtResumedAt;
		igtBanked = Math.max(igtBanked, MIN_NANOS);
		igtTicking = false;
		rtaEnd = Math.max(now, rtaStart + MIN_NANOS);
		state = State.FINISHED;
	}

	public void reset() {
		state = State.IDLE;
		igtTicking = false;
	}

	public long rtaMillis() {
		return switch (state) {
			case IDLE, READY -> 0;
			case RUNNING -> (System.nanoTime() - rtaStart) / 1_000_000;
			case FINISHED -> (rtaEnd - rtaStart) / 1_000_000;
		};
	}

	public long igtMillis() {
		if (state == State.IDLE || state == State.READY) return 0;
		long nanos = igtBanked + (igtTicking ? System.nanoTime() - igtResumedAt : 0);
		return nanos / 1_000_000;
	}
}
