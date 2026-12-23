package com.blockspeedrun.timer;

/**
 * Where the player asked to spawn in a set seed world, typed on the Create New World screen. A
 * blank coordinate keeps the world's own. The height can't be chosen: it comes from the ground there.
 */
public final class CustomSpawn {
	/**
	 * Just short of the world border. The game loads the chunks around the spawn before you join, and some
	 * versions wait forever for the ones past the edge of the world.
	 */
	private static final int MAX = 29_999_000;
	/**
	 * The choice for a world whose creation has only just begun, on the thread that creates it.
	 * SeedQueue makes worlds on a thread of its own while another one is being created or played.
	 */
	private static final ThreadLocal<CustomSpawn> CHOSEN = new ThreadLocal<>();

	private final Integer x;
	private final Integer z;
	private double[] spot;

	private CustomSpawn(Integer x, Integer z) {
		this.x = x;
		this.z = z;
	}

	/** Whether a spawn box may hold this text: a whole number up to the limit, or the start of one. */
	public static boolean isAllowed(String text) {
		return text.isEmpty() || text.equals("-") || parse(text) != null;
	}

	private static Integer parse(String text) {
		if (text == null || !text.matches("-?[0-9]{1,8}")) return null;
		int value = Integer.parseInt(text);
		return Math.abs(value) <= MAX ? value : null;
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

	/** Remembers the exact spot the player starts at, once the ground there is known. */
	public void setSpot(double x, double y, double z) {
		spot = new double[] {x, y, z};
		BlockSpeedRunClient.LOGGER.info("Custom spawn for this set seed world: {}, {}, {}", x, y, z);
	}

	/** The x, y and z the player starts at, or null if there is no ground there to stand on. */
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
