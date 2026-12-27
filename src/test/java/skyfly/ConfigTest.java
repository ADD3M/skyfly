package skyfly;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigTest {
	@TempDir
	Path dir;

	private Config load(String text) throws IOException {
		return Config.load(Files.writeString(this.dir.resolve("skyfly.properties"), text));
	}

	@Test
	void missingFileIsCreatedWithTheDefaults() {
		Path file = this.dir.resolve("config/skyfly.properties");
		Config defaults = new Config(true, 5.0, true, false);

		assertEquals(defaults, Config.load(file));
		assertEquals(defaults, Config.load(file), "the created file should mean the same");
	}

	@Test
	void savedSettingsLoadBackTheSame() throws IOException {
		Path file = Files.writeString(this.dir.resolve("skyfly.properties"), "enabled=true");
		Config changed = new Config(false, 12.5, false, true);

		changed.save(file);
		assertEquals(changed, Config.load(file));
	}

	@Test
	void offMeansOff() throws IOException {
		assertFalse(this.load("enabled=off").enabled());
	}

	@Test
	void sleepingByDayCanBeTurnedOn() throws IOException {
		assertTrue(this.load("sleep_in_day=true").sleepInDay());
	}

	@Test
	void secondsStayBetween1And60() throws IOException {
		assertEquals(1.0, this.load("seconds=0").seconds());
		assertEquals(60.0, this.load("seconds=999").seconds());
	}

	@Test
	void secondsThatAreNotANumberFallBackTo5() throws IOException {
		assertEquals(5.0, this.load("seconds=fast").seconds());
		assertEquals(5.0, this.load("seconds=NaN").seconds());
	}
}
