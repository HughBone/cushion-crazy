package dev.cushionsfixed;

import net.minecraft.world.phys.Vec3;

/**
 * Duck interface implemented by {@link dev.cushionsfixed.mixin.CushionMixin} on {@code Cushion}.
 */
public interface CushionAccess {
	boolean cushionsfixed$isGlowing();

	void cushionsfixed$setGlowing(boolean glowing);

	int cushionsfixed$getLastRedstoneSignal();

	void cushionsfixed$setLastRedstoneSignal(int signal);

	void cushionsfixed$moveByPiston(Vec3 delta);

	void cushionsfixed$tickFixed();
}
