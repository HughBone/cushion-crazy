package dev.cushionsfixed.mixin;

import dev.cushionsfixed.CushionRedstone;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ComparatorBlock.class)
public abstract class ComparatorBlockMixin {
	/**
	 * Bonus: Comparators read a cushion's color as signal strength 1..15 (directly behind or through a solid block),
	 * turning cushions into visual read/write 4-bit hex memory cells.
	 */
	@Inject(method = "getInputSignal", at = @At("RETURN"), cancellable = true)
	private void cushionsfixed$readCushionColor(
			Level level,
			BlockPos pos,
			BlockState state,
			CallbackInfoReturnable<Integer> cir
	) {
		int current = cir.getReturnValue();
		if (current >= 15) {
			return;
		}
		Direction facing = state.getValue(DiodeBlock.FACING);
		BlockPos behind = pos.relative(facing);
		int cushionSignal = CushionRedstone.getComparatorSignalAt(level, behind);
		if (cushionSignal == 0) {
			BlockState behindState = level.getBlockState(behind);
			if (behindState.isRedstoneConductor(level, behind)) {
				cushionSignal = CushionRedstone.getComparatorSignalAt(level, behind.relative(facing));
			}
		}
		if (cushionSignal > current) {
			cir.setReturnValue(cushionSignal);
		}
	}
}
