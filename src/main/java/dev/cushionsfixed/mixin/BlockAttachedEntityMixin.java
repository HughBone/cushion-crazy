package dev.cushionsfixed.mixin;

import dev.cushionsfixed.CushionAccess;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockAttachedEntity.class)
public abstract class BlockAttachedEntityMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void cushionsfixed$tickCushion(CallbackInfo ci) {
		if ((Object) this instanceof CushionAccess access) {
			access.cushionsfixed$tickFixed();
		}
	}

	/**
	 * Feature 3 & 4: Prevent cushions from dying on move(); instead move cleanly when pushed by pistons.
	 */
	@Inject(method = "move", at = @At("HEAD"), cancellable = true)
	private void cushionsfixed$moveCushion(MoverType type, Vec3 movement, CallbackInfo ci) {
		if ((Object) this instanceof CushionAccess access) {
			if (type == MoverType.PISTON && movement.lengthSqr() > 0.0) {
				access.cushionsfixed$moveByPiston(movement);
			}
			ci.cancel();
		}
	}

	/**
	 * Feature 3: Prevent entity pushing from killing/popping cushions.
	 */
	@Inject(method = "push", at = @At("HEAD"), cancellable = true)
	private void cushionsfixed$ignorePush(double x, double y, double z, CallbackInfo ci) {
		if ((Object) this instanceof Cushion) {
			ci.cancel();
		}
	}
}
