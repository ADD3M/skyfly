package skyfly;

import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

/** The settings screen that Mod Menu opens. Changes are applied and saved when it closes. */
final class ConfigScreen extends OptionsSubScreen {
	private final Config before = Config.get();
	private final int secondsBefore = (int) Math.round(this.before.seconds());

	private final OptionInstance<Boolean> enabled = toggle("enabled", this.before.enabled());
	private final OptionInstance<Integer> seconds = new OptionInstance<>("skyfly.options.seconds", tooltip("seconds"),
			(caption, value) -> Component.translatable("skyfly.options.seconds.value", caption, value),
			new OptionInstance.IntRange(1, 60), this.secondsBefore, value -> { });
	private final OptionInstance<Boolean> duringSleep = toggle("during_sleep", this.before.duringSleep());
	private final OptionInstance<Boolean> sleepInDay = toggle("sleep_in_day", this.before.sleepInDay());

	ConfigScreen(Screen parent) {
		super(parent, Minecraft.getInstance().options, Component.translatable("skyfly.options.title"));
	}

	private static OptionInstance<Boolean> toggle(String key, boolean value) {
		return OptionInstance.createBoolean("skyfly.options." + key, tooltip(key), value);
	}

	private static <T> OptionInstance.TooltipSupplier<T> tooltip(String key) {
		return OptionInstance.cachedConstantTooltip(Component.translatable("skyfly.options." + key + ".tooltip"));
	}

	@Override
	protected void addOptions() {
		this.list.addBig(this.enabled);
		this.list.addBig(this.seconds);
		this.list.addBig(this.duringSleep);
		this.list.addBig(this.sleepInDay);
	}

	@Override
	public void removed() {
		// The slider only has whole seconds; keep a value like 2.5 from the file unless it was moved.
		double seconds = this.seconds.get() == this.secondsBefore ? this.before.seconds() : this.seconds.get();
		Config after = new Config(this.enabled.get(), seconds, this.duringSleep.get(), this.sleepInDay.get());
		if (!after.equals(this.before)) {
			Config.set(after);
		}
	}
}
