package com.blockspeedrun.timer;

/**
 * Where the player asked to spawn in a set seed world, typed on the Create New World screen. It has
 * to be a block the game itself could start them in: one within the spawn radius of the world spawn,
 * with ground the game allows.
 * A blank coordinate keeps the world spawn's own. The height can't be chosen: it comes from the ground.
 */
public final class CustomSpawn {
	/** The spawn radius the game starts with. A world with a bigger one still only allows this much. */
	public static final int RADIUS = 10;
	/** Just short of the world border. */
	private static final int MAX = 29_999_000;
	/**
	 * The choice for a world whose creation has only just begun, on the thread that creates it.
	 * SeedQueue makes worlds on a thread of its own while another one is being created or played.
	 */
	private static final ThreadLocal<CustomSpawn> CHOSEN = new ThreadLocal<>();

	private final Integer x;
	private final Integer z;
	private double[] spot;
	private String refusal;
	private Object[] refused;

	private CustomSpawn(Integer x, Integer z) {
		this.x = x;
		this.z = z;
	}

	/** Whether a spawn box may hold this text: a coordinate up to the limit, or the start of one. */
	public static boolean isAllowed(String text) {
		return text.isEmpty() || text.equals("-") || parse(text) != null;
	}

	/**
	 * The block a typed coordinate is in, or null if it isn't one. It's a whole number, or ends in .5 for
	 * the middle of a block, where the player stands: 120 and 120.5 are one block, and so are -44 and -43.5.
	 */
	private static Integer parse(String text) {
		if (text == null || !text.matches("-?[0-9]{1,8}([.]5?)?")) return null;
		double value = Double.parseDouble(text);
		return Math.abs(value) <= MAX ? (int) Math.floor(value) : null;
	}

	/** Called when a world is created on the Create New World screen. Random seed worlds never get a custom spawn. */
	public static void choose(boolean setSeed, Fields fields) {
		Integer x = parse(fields.x);
		Integer z = parse(fields.z);
		if (setSeed && (x != null || z != null)) CHOSEN.set(new CustomSpawn(x, z));
		else CHOSEN.remove();
	}

	/** The choice for the world this thread is creating, or null. Each choice is for one world only. */
	public static CustomSpawn take() {
		CustomSpawn chosen = CHOSEN.get();
		CHOSEN.remove();
		return chosen;
	}

	public int x(int worldSpawnX) {
		return x != null ? x : worldSpawnX;
	}

	public int z(int worldSpawnZ) {
		return z != null ? z : worldSpawnZ;
	}

	/**
	 * Whether the chosen block is at most this far below and above the world spawn, in both X and Z. If it
	 * isn't, the player is told what is once they're in the world.
	 */
	public boolean isInRadius(int worldSpawnX, int worldSpawnZ, int below, int above) {
		int x = x(worldSpawnX);
		int z = z(worldSpawnZ);
		if (x >= worldSpawnX - below && x <= worldSpawnX + above && z >= worldSpawnZ - below && z <= worldSpawnZ + above) {
			return true;
		}
		refusal = "blockspeedrun.spawn.outside";
		refused = new Object[] {middle(x), middle(z), middle(worldSpawnX - below), middle(worldSpawnX + above),
				middle(worldSpawnZ - below), middle(worldSpawnZ + above)};
		BlockSpeedRunClient.LOGGER.warn("{}, {} is outside the spawn radius (X {} to {}, Z {} to {}), so the player starts at the normal spawn", refused);
		return false;
	}

	/** The game never starts a player at the chosen block, so they're told that once they're in the world. */
	public void refuseGround(int worldSpawnX, int worldSpawnZ) {
		refusal = "blockspeedrun.spawn.ground";
		refused = new Object[] {middle(x(worldSpawnX)), middle(z(worldSpawnZ))};
		BlockSpeedRunClient.LOGGER.warn("The game never starts a player at {}, {}, so the player starts at the normal spawn", refused);
	}

	/** The coordinate of the middle of a block, as it's typed. */
	private static String middle(int block) {
		return block >= 0 ? block + ".5" : "-" + (-block - 1) + ".5";
	}

	/** The message that says why the choice was refused, or null if it wasn't. */
	public String refusal() {
		return refusal;
	}

	/** What goes in that message: the chosen X and Z, then the allowed range of each if the choice was outside the radius. */
	public Object[] refused() {
		return refused;
	}

	/** Remembers the exact spot the player starts at, once the ground there is known. */
	public void setSpot(double x, double y, double z) {
		spot = new double[] {x, y, z};
		BlockSpeedRunClient.LOGGER.info("Custom spawn for this set seed world: {}, {}, {}", x, y, z);
	}

	/** The x, y and z the player starts at, or null to leave them at the normal spawn. */
	public double[] spot() {
		return spot;
	}

	/** What the spawn boxes on the Create New World screen hold. */
	public static final class Fields {
		public String x = "";
		public String z = "";

		/**
		 * What was typed for the worlds the Atum mod creates. Atum opens a new screen for every reset, so
		 * this is kept in the settings, like Atum keeps its seed.
		 */
		public static Fields forAtum() {
			ModConfig config = ModConfig.get();
			Fields fields = new Fields();
			if (parse(config.atumSpawnX) != null) fields.x = config.atumSpawnX;
			if (parse(config.atumSpawnZ) != null) fields.z = config.atumSpawnZ;
			return fields;
		}

		public void saveForAtum() {
			ModConfig config = ModConfig.get();
			if (x.equals(config.atumSpawnX) && z.equals(config.atumSpawnZ)) return;
			config.atumSpawnX = x;
			config.atumSpawnZ = z;
			ModConfig.save();
		}

		/** What the boxes on this new Create New World screen start with. */
		public static Fields forScreen(Object screen) {
			return isAtum(screen) ? forAtum() : new Fields();
		}

		/** Whether this is Atum's own kind of Create New World screen: its settings, or one that is creating a world. */
		public static boolean isAtum(Object screen) {
			return screen.getClass().getName().equals("me.voidxwalker.autoreset.AtumCreateWorldScreen");
		}
	}

	/** The Create New World screen. */
	public interface Screen {
		Fields blockspeedrun$spawnFields();
	}

	/** The singleplayer server, which carries the choice from the world's creation to the player's first join. */
	public interface Server {
		CustomSpawn blockspeedrun$customSpawn();

		void blockspeedrun$clearCustomSpawn();
	}
}
