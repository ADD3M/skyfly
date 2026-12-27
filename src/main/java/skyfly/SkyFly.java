package skyfly;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.ClientClockManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.ClockNetworkState;
import net.minecraft.world.clock.ClockTimeMarker;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Turns the instant night skip into a time-lapse that plays while people sleep.
 *
 * <p>Once enough players are in bed the server waits 100 ticks, then moves the overworld clock to
 * morning. We start winding the client's clock forward as soon as that wait begins, so the sky
 * reaches morning just as everyone gets up. If the night is not skipped after all, the sky winds
 * back. If we get no warning, the flight starts at the skip instead.
 *
 * <p>The game blends the sky between ticks, so the motion is smooth at any frame rate. The server
 * is never involved.
 */
public final class SkyFly {
	static final Logger LOGGER = LoggerFactory.getLogger("SkyFly");

	private static final long DAY = 24_000L;
	/** Smaller corrections than this are ordinary clock syncs. */
	private static final long MIN_JUMP = 200L;
	/** Sleeping lands at the wake-up time. "/time set day" lands at 1000 and should stay instant. */
	private static final long MORNING_END = 1_000L;
	/** Where the game's "night" time marker is, and where sleeping by day takes you. */
	private static final long NIGHTFALL = 13_000L;
	/** How long the server waits between "enough players in bed" and morning. */
	private static final int SLEEP_TICKS = 100;
	/** How much longer to wait for a slow server before giving up on the skip. */
	private static final int PATIENCE_TICKS = 200;
	private static final int RETURN_TICKS = 40;
	private static final int SETTLE_TICKS = 20;
	private static final int VEIL_TICKS = 10;

	/** The server's clock as last sent on this connection, or null before the first sync. */
	private static ServerClock server;
	private static Flight flight;
	/** True while we write to the clock ourselves. */
	private static boolean writing;
	/** Stops one stay in bed from starting more than one flight. */
	private static boolean sleepHandled;
	/** True while the player sleeps by day. The integrated server's thread reads it to pick the wake-up time. */
	private static volatile boolean napping;

	/** 0 shows the game's dark sleeping overlay as usual, VEIL_TICKS hides it completely. */
	private static int veilHidden;
	private static int awakeTicks;

	private SkyFly() {
	}

	/** Called with each clock update; returns the update the client should apply. */
	public static Map<Holder<WorldClock>, ClockNetworkState> onClockUpdate(
			ClientClockManager manager, long gameTime, Map<Holder<WorldClock>, ClockNetworkState> updates) {
		if (writing) {
			return updates;
		}

		Holder<WorldClock> clock = null;
		for (Holder<WorldClock> key : updates.keySet()) {
			if (key.is(WorldClocks.OVERWORLD)) {
				clock = key;
				break;
			}
		}
		if (clock == null) {
			return updates;
		}

		ClockNetworkState state = updates.get(clock);
		ServerClock previous = server;
		server = new ServerClock(manager, clock, gameTime, state);

		if (previous == null || previous.manager != manager) {
			flight = null;
			Config config = Config.get();
			LOGGER.info("Watching the sky (enabled={}, seconds={}, during_sleep={}).",
					config.enabled(), config.seconds(), config.duringSleep());
			return updates;
		}

		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return updates;
		}

		long to = state.totalTicks();

		if (flight != null) {
			// The real clock moved mid-flight. Follow small corrections and the skip we are
			// waiting for, obey anything else.
			if (Math.abs(to - previous.now(gameTime)) < MIN_JUMP || flight.isAwaitedWakeUp(to)) {
				return withClock(updates, clock, flight.shown());
			}
			flight = null;
			LOGGER.info("Time was changed to {} mid-flight, stopping.", to);
			return updates;
		}

		long from = level.getOverworldClockTime();
		if (!isNightSkip(from, to)) {
			if (Math.abs(to - from) >= MIN_JUMP) {
				LOGGER.info("Time jumped from {} to {}. Not a night skip, leaving it instant.", from, to);
			}
			return updates;
		}
		if (!Config.get().enabled()) {
			return updates;
		}

		LOGGER.info("Night skipped without warning, flying from {} to {}.", from, to);
		flight = new Flight(from, Config.get().durationTicks(), gameTime);
		return withClock(updates, clock, flight.shown());
	}

	/** Called with each action bar message, which is how servers announce who is sleeping. */
	public static void onOverlayMessage(Component message) {
		if (!(message.getContents() instanceof TranslatableContents contents)) {
			return;
		}
		switch (contents.getKey()) {
			case "sleep.skipping_night" -> onSleepStarted(Minecraft.getInstance().level);
			case "sleep.players_sleeping" -> onSleepStopped();
			default -> {
			}
		}
	}

	/** Called at the start of each client tick, before the world and sky update. */
	public static void onClientTick(Minecraft minecraft) {
		ClientLevel level = minecraft.level;
		LocalPlayer player = minecraft.player;
		if (level == null || player == null) {
			flight = null;
			sleepHandled = false;
			napping = false;
			veilHidden = 0;
			return;
		}

		boolean sleeping = player.isSleeping();
		if (isPrivate(minecraft.getSingleplayerServer())) {
			// Private worlds announce nothing, but the only player in bed is always enough,
			// unless the players_sleeping_percentage game rule turns night skipping off.
			if (sleeping && !sleepHandled) {
				sleepHandled = true;
				ServerLevel overworld = minecraft.getSingleplayerServer().overworld();
				napping = canNap(overworld);
				if (overworld.canSleepThroughNights()) {
					onSleepStarted(level);
				}
			} else if (!sleeping && sleepHandled) {
				sleepHandled = false;
				onSleepStopped();
				napping = false;
			}
		} else {
			napping = false;
		}

		tickFlight(level);
		tickVeil(sleeping);
	}

	/** Called with the local player's sleep timer, which sets how dark the sleeping overlay is. */
	public static int filterSleepTimer(int timer) {
		return timer * (VEIL_TICKS - veilHidden) / VEIL_TICKS;
	}

	/** Whether beds should work although it is day. Never on servers or in worlds open to others. */
	public static boolean canNap(Level level) {
		return level instanceof ServerLevel serverLevel && isPrivate(serverLevel.getServer())
				&& level.isBrightOutside() && Config.get().enabled() && Config.get().sleepInDay();
	}

	/** Called when the server skips time for sleepers; returns the time of day they should wake up at. */
	public static ResourceKey<ClockTimeMarker> wakeUpMarker(ResourceKey<ClockTimeMarker> vanilla) {
		return napping ? ClockTimeMarkers.NIGHT : vanilla;
	}

	private static long wakeUpTimeOfDay() {
		return napping ? NIGHTFALL : 0L;
	}

	private static boolean isPrivate(MinecraftServer server) {
		return server instanceof IntegratedServer integrated && !integrated.isPublished();
	}

	private static void onSleepStarted(ClientLevel level) {
		Config config = Config.get();
		if (!config.enabled() || !config.duringSleep() || level == null || server == null) {
			return;
		}
		if (server.state.rate() <= 0.0F) {
			return; // time is stopped, so the night will not be skipped
		}
		if (flight != null && !flight.returning) {
			return;
		}

		long gameTime = level.getGameTime();
		double from = flight != null ? flight.shownTime : level.getOverworldClockTime();
		long timeOfDay = wakeUpTimeOfDay();
		long wakeUp = (Math.floorDiv((long) server.now(gameTime) - timeOfDay, DAY) + 1) * DAY + timeOfDay;
		LOGGER.info("Sleeping through the {}, flying from {} to {}.", napping ? "day" : "night", (long) from, wakeUp);
		flight = new Flight(from, Math.max(config.durationTicks(), SLEEP_TICKS), gameTime);
		flight.waiting = true;
		flight.wakeUp = wakeUp;
	}

	private static void onSleepStopped() {
		if (flight != null && flight.waiting && server.state.totalTicks() < flight.wakeUp) {
			LOGGER.info("The night was not skipped, flying back.");
			flight.turnBack();
		}
	}

	private static void tickFlight(ClientLevel level) {
		if (flight == null) {
			return;
		}

		Flight current = flight;
		long gameTime = level.getGameTime();
		if (!current.advance(gameTime)) {
			return; // paused
		}

		ClockNetworkState next;
		if (current.finished()) {
			next = state(server.now(gameTime), server.state.rate());
			flight = null;
		} else {
			next = current.shown();
		}

		writing = true;
		try {
			server.manager.handleUpdates(gameTime, Map.of(server.clock, next));
		} finally {
			writing = false;
		}
	}

	private static void tickVeil(boolean sleeping) {
		awakeTicks = sleeping ? 0 : awakeTicks + 1;
		if (flight != null && flight.fromBed()) {
			veilHidden = Math.min(veilHidden + 1, VEIL_TICKS);
		} else if (flight != null && flight.returning) {
			veilHidden = Math.max(veilHidden - 1, 0);
		} else if (awakeTicks > 2 * VEIL_TICKS) {
			veilHidden = 0; // the game's own fade after waking is over
		}
	}

	static boolean isNightSkip(long from, long to) {
		long jump = to - from;
		return jump >= MIN_JUMP && jump <= DAY + MIN_JUMP && Math.floorMod(to - wakeUpTimeOfDay(), DAY) < MORNING_END;
	}

	private static Map<Holder<WorldClock>, ClockNetworkState> withClock(
			Map<Holder<WorldClock>, ClockNetworkState> updates, Holder<WorldClock> clock, ClockNetworkState state) {
		Map<Holder<WorldClock>, ClockNetworkState> copy = new HashMap<>(updates);
		copy.put(clock, state);
		return copy;
	}

	private static ClockNetworkState state(double time, float rate) {
		long whole = (long) Math.floor(time);
		return new ClockNetworkState(whole, (float) (time - whole), rate);
	}

	/** Eases in and out over 0 to 1. */
	private static double ease(double x) {
		double t = Math.clamp(x, 0.0, 1.0);
		return t * t * (3.0 - 2.0 * t);
	}

	/** The server's clock at a known game time, from which its time at any other can be worked out. */
	private record ServerClock(ClientClockManager manager, Holder<WorldClock> clock, long gameTime,
			ClockNetworkState state) {
		double now(long at) {
			return this.state.totalTicks() + this.state.partialTick()
					+ (double) this.state.rate() * (at - this.gameTime);
		}
	}

	private static final class Flight {
		private final double start;
		private final int duration;
		private int elapsed;
		private long lastGameTime;
		private double shownTime;

		/** Set when we left before the skip happened: the time we expect the server to jump to. */
		private boolean waiting;
		private long wakeUp;
		private boolean returning;

		// When the destination changes, the gap this would open is faded out instead of snapping.
		private double gap;
		private int gapElapsed;
		private int gapDuration;

		Flight(double start, int duration, long gameTime) {
			this.start = start;
			this.duration = duration;
			this.lastGameTime = gameTime;
			this.shownTime = start;
		}

		boolean isAwaitedWakeUp(long time) {
			return this.waiting && time >= this.wakeUp && time < this.wakeUp + DAY / 2;
		}

		/** Whether this flight started from bed and has not turned back. */
		boolean fromBed() {
			return this.wakeUp != 0 && !this.returning;
		}

		void turnBack() {
			this.waiting = false;
			this.returning = true;
			this.gap = this.shownTime - server.now(this.lastGameTime);
			this.gapElapsed = 0;
			this.gapDuration = RETURN_TICKS;
		}

		/** Moves one tick on. Returns false if the world is not ticking. */
		boolean advance(long gameTime) {
			if (gameTime == this.lastGameTime) {
				return false;
			}
			this.lastGameTime = gameTime;
			this.elapsed++;
			double real = server.now(gameTime);
			double progress = ease((double) this.elapsed / this.duration);

			if (this.waiting) {
				if (real >= this.wakeUp) {
					// The server has skipped ahead too. From here on, aim for its clock.
					this.waiting = false;
					this.gap = (this.wakeUp - real) * progress;
					this.gapElapsed = 0;
					this.gapDuration = Math.abs(this.gap) > 5.0 ? SETTLE_TICKS : 0;
				} else if (this.elapsed >= this.duration + PATIENCE_TICKS) {
					LOGGER.info("The server never skipped the night, flying back.");
					this.turnBack();
				}
			}

			double base;
			if (this.returning) {
				base = real;
			} else {
				double target = this.waiting ? this.wakeUp : real;
				base = this.start + (target - this.start) * progress;
			}
			if (this.gapElapsed < this.gapDuration) {
				this.gapElapsed++;
				base += this.gap * (1.0 - ease((double) this.gapElapsed / this.gapDuration));
			}
			this.shownTime = base;
			return true;
		}

		boolean finished() {
			return !this.waiting && this.gapElapsed >= this.gapDuration
					&& (this.returning || this.elapsed >= this.duration);
		}

		/** What the sky should show now. Rate 0 stops the game advancing it on its own. */
		ClockNetworkState shown() {
			return state(this.shownTime, 0.0F);
		}
	}
}
