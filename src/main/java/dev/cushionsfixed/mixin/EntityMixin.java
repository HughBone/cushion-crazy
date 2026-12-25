package dev.cushionsfixed.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.Cushion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
	/**
	 * Bonus: Extend cushion render culling distance so large full-color cushion displays stay crisp from afar.
	 */
	@Inject(method = "shouldRenderAtSqrDistance", at = @At("HEAD"), cancellable = true)
	private void cushionsfixed$extendCushionRenderDistance(double distanceSqr, CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof Cushion) {
			double maxDist = 2.0 * 64.0 * Entity.getViewScale();
			cir.setReturnValue(distanceSqr < maxDist * maxDist);
		}
	}
}
