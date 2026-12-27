package skyfly;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.Map;

import net.minecraft.SharedConstants;
import net.minecraft.client.ClientClockManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.ClockNetworkState;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/** Plays nights through the game's real client clock, with the mod's mixins applied to it. */
class SkyFlyTest {
	private static final long NIGHT = 13_000L;
	private static final long MORNING = 24_000L;
	/** The 100 ticks sleeping takes, plus the one in which the flight takes off. */
	private static final int FULL_FLIGHT = 101;

	private final Holder<WorldClock> overworld =
			Holder.Reference.createStandAlone(new HolderOwner<>() { }, WorldClocks.OVERWORLD);
	private final ClientClockManager clocks = new ClientClockManager();
	private final Minecraft minecraft = mock(Minecraft.class);
	private final ServerLevel serverLevel = mock(ServerLevel.class);
	private MockedStatic<Minecraft> getInstance;

	private long gameTime;
	private long serverTime = NIGHT;

	@BeforeAll
	static void startRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@BeforeEach
	void joinPrivateWorldAtNight() {
		this.getInstance = mockStatic(Minecraft.class);
		this.getInstance.when(Minecraft::getInstance).thenReturn(this.minecraft);
		this.minecraft.level = mock(ClientLevel.class);
		this.minecraft.player = mock(LocalPlayer.class);
		when(this.minecraft.level.getGameTime()).thenAnswer(call -> this.gameTime);
		when(this.minecraft.level.getOverworldClockTime()).thenAnswer(call -> this.sky());

		IntegratedServer server = mock(IntegratedServer.class);
		when(this.minecraft.getSingleplayerServer()).thenReturn(server);
		when(server.overworld()).thenReturn(this.serverLevel);
		when(this.serverLevel.canSleepThroughNights()).thenReturn(true);

		this.setServerTime(NIGHT);
	}

	@AfterEach
	void leave() {
		this.minecraft.level = null;
		SkyFly.onClientTick(this.minecraft);
		this.getInstance.close();
	}

	private long sky() {
		return this.clocks.getInstance(this.overworld).totalTicks();
	}

	private void setServerTime(long time) {
		this.serverTime = time;
		this.clocks.handleUpdates(this.gameTime, Map.of(this.overworld, new ClockNetworkState(time, 0.0F, 1.0F)));
	}

	private void setSleeping(boolean sleeping) {
		when(this.minecraft.player.isSleeping()).thenReturn(sleeping);
	}

	/** Runs the game on, checking that the sky never moves backwards. */
	private void tickForwards(int ticks) {
		for (int i = 0; i < ticks; i++) {
			long before = this.sky();
			this.tick(1);
			assertTrue(this.sky() >= before, "the sky went back from " + before + " to " + this.sky());
		}
	}

	private void tick(int ticks) {
		for (int i = 0; i < ticks; i++) {
			SkyFly.onClientTick(this.minecraft);
			this.gameTime++;
			this.serverTime++;
			this.clocks.tick(this.gameTime);
		}
	}

	@Test
	void skyReachesMorningAsThePlayerGetsUp() {
		this.setSleeping(true);
		this.tickForwards(50);
		assertTrue(this.sky() > NIGHT + 1_000L && this.sky() < MORNING, "should be on its way, was " + this.sky());
		this.tickForwards(FULL_FLIGHT - 50);
		assertEquals(MORNING, this.sky());

		this.setServerTime(MORNING);
		this.setSleeping(false);
		this.tickForwards(100);
		assertEquals(this.serverTime, this.sky());
	}

	@Test
	void skyWaitsAtMorningForASlowServer() {
		this.setSleeping(true);
		this.tickForwards(250);
		assertEquals(MORNING, this.sky());

		this.setServerTime(MORNING);
		this.tickForwards(50);
		assertEquals(this.serverTime, this.sky());
	}

	@Test
	void skyFliesBackIfThePlayerGetsUpEarly() {
		this.setSleeping(true);
		this.tick(50);
		this.setSleeping(false);
		this.tick(50);
		assertEquals(this.serverTime, this.sky());
	}

	@Test
	void skyStaysPutWhenTheWorldNeverSkipsNights() {
		when(this.serverLevel.canSleepThroughNights()).thenReturn(false);
		this.setSleeping(true);
		this.tick(100);
		assertEquals(this.serverTime, this.sky());
	}

	@Test
	void onServersTheSleepMessagesStartAndStopTheFlight() {
		when(this.minecraft.getSingleplayerServer()).thenReturn(null);
		SkyFly.onOverlayMessage(Component.translatable("sleep.skipping_night"));
		this.tickForwards(FULL_FLIGHT);
		assertEquals(MORNING, this.sky());

		SkyFly.onOverlayMessage(Component.translatable("sleep.players_sleeping", 0, 1));
		this.tick(50);
		assertEquals(this.serverTime, this.sky());
	}

	@Test
	void skyFliesAfterASkipThatCameWithoutWarning() {
		this.setServerTime(MORNING);
		assertEquals(NIGHT, this.sky());
		this.tickForwards(FULL_FLIGHT);
		assertEquals(this.serverTime, this.sky());
	}

	@Test
	void timeSetDayStaysInstant() {
		this.setServerTime(MORNING + 1_000L);
		assertEquals(MORNING + 1_000L, this.sky());
	}
}
