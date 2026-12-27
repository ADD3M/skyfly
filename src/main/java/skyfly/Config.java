package skyfly;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;

/** Settings from config/skyfly.properties, read once and created with defaults if missing. */
record Config(boolean enabled, double seconds, boolean duringSleep, boolean sleepInDay) {
	private static final double DEFAULT_SECONDS = 5.0;
	private static final Config DEFAULTS = new Config(true, DEFAULT_SECONDS, true, false);
	private static final String FILE = """
			# SkyFly settings. Restart the game after changing them here.
			enabled=%s
			# How long the night takes to fly past, in seconds (1 to 60).
			# While people sleep it is never shorter than the 5 seconds sleeping takes.
			seconds=%s
			# true: fly while people are in bed. false: fly after everyone gets up.
			during_sleep=%s
			# true: beds also work by day and take you to nightfall. Single-player only.
			sleep_in_day=%s
			""";
	private static volatile Config instance;

	static Config get() {
		if (instance == null) {
			instance = load(file());
		}
		return instance;
	}

	/** Switches to these settings at once and saves them. */
	static void set(Config config) {
		instance = config;
		config.save(file());
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("skyfly.properties");
	}

	int durationTicks() {
		return (int) Math.round(this.seconds * 20.0);
	}

	static Config load(Path file) {
		Properties properties = new Properties();
		try {
			if (Files.exists(file)) {
				try (Reader reader = Files.newBufferedReader(file)) {
					properties.load(reader);
				}
			} else {
				DEFAULTS.save(file);
			}
		} catch (IOException | IllegalArgumentException e) {
			SkyFly.LOGGER.warn("Could not read {}, using defaults", file, e);
		}

		double seconds = DEFAULT_SECONDS;
		try {
			seconds = Double.parseDouble(properties.getProperty("seconds", "5").trim());
		} catch (NumberFormatException e) {
			SkyFly.LOGGER.warn("'seconds' in {} is not a number, using 5", file);
		}
		if (Double.isNaN(seconds)) {
			seconds = DEFAULT_SECONDS;
		}
		return new Config(isOn(properties, "enabled", "true"), Math.clamp(seconds, 1.0, 60.0),
				isOn(properties, "during_sleep", "true"), isOn(properties, "sleep_in_day", "false"));
	}

	void save(Path file) {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, FILE.formatted(this.enabled, this.seconds, this.duringSleep, this.sleepInDay));
		} catch (IOException e) {
			SkyFly.LOGGER.warn("Could not save {}", file, e);
		}
	}

	private static boolean isOn(Properties properties, String key, String fallback) {
		return Boolean.parseBoolean(properties.getProperty(key, fallback).trim());
	}
}
