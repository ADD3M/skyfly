package skyfly;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;

/** Settings from config/skyfly.properties, read once and created with defaults if missing. */
record Config(boolean enabled, double seconds, boolean duringSleep) {
	private static final double DEFAULT_SECONDS = 5.0;
	private static final String DEFAULT_FILE = """
			# SkyFly settings. Restart the game after changing them.
			enabled=true
			# How long the night takes to fly past, in seconds (1 to 60).
			# While people sleep it is never shorter than the 5 seconds sleeping takes.
			seconds=5
			# true: fly while people are in bed. false: fly after everyone gets up.
			during_sleep=true
			""";
	private static Config instance;

	static Config get() {
		if (instance == null) {
			instance = load(FabricLoader.getInstance().getConfigDir().resolve("skyfly.properties"));
		}
		return instance;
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
				Files.createDirectories(file.getParent());
				Files.writeString(file, DEFAULT_FILE);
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
		return new Config(isOn(properties, "enabled"), Math.clamp(seconds, 1.0, 60.0), isOn(properties, "during_sleep"));
	}

	private static boolean isOn(Properties properties, String key) {
		return !"false".equalsIgnoreCase(properties.getProperty(key, "true").trim());
	}
}
