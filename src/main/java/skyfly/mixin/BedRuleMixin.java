package skyfly.mixin;

import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import skyfly.SkyFly;

@Mixin(BedRule.class)
abstract class BedRuleMixin {
	@Shadow
	@Final
	private BedRule.Rule canSleep;

	/** Asked both when getting into bed and on every tick in it. */
	@Inject(method = "canSleep(Lnet/minecraft/world/level/Level;)Z", at = @At("RETURN"), cancellable = true)
	private void skyfly$allowSleepingByDay(Level level, CallbackInfoReturnable<Boolean> cir) {
		if (this.canSleep == BedRule.Rule.WHEN_DARK && SkyFly.canNap(level)) {
			cir.setReturnValue(true);
		}
	}
}
