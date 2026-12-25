package dev.cushionsfixed;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.world.item.CushionItem;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public enum CushionDispenseBehavior implements DispenseBehavior {
	INSTANCE;

	@Override
	public MapCodec<CushionDispenseBehavior> codec() {
		return MapCodec.unit(INSTANCE);
	}

	@Override
	public DispenseResult execute(BlockSource source, ItemStack stack) {
		ServerLevel level = source.level();
		Direction facing = source.state().getValue(DispenserBlock.FACING);
		BlockPos targetPos = source.pos().relative(facing);
		if (stack.getItem() instanceof CushionItem) {
			double y = CushionPlacement.findAutoStackY(level, targetPos.getX(), targetPos.getZ(), targetPos.getY());
			Vec3 spawnPos = new Vec3(targetPos.getX() + 0.5, y, targetPos.getZ() + 0.5);
			float yRot = facing.getAxis().isHorizontal() ? facing.toYRot() : 0.0F;
			Cushion placed = CushionPlacement.spawnCushion(level, stack, null, spawnPos, yRot);
			return placed == null ? DispenseResult.stoppingFailure() : DispenseResult.success(stack);
		}
		DyeColor dyeColor = stack.get(DataComponents.DYE);
		if (dyeColor != null) {
			List<Cushion> cushions = level.getEntitiesOfClass(Cushion.class, new AABB(targetPos));
			boolean dyedAny = false;
			for (Cushion cushion : cushions) {
				if (cushion.getColor() != dyeColor) {
					cushion.setColor(dyeColor);
					CushionRedstone.notifyComparators(level, cushion.blockPosition());
					level.sendParticles(
							new BlockParticleOption(ParticleTypes.BLOCK, Blocks.WOOL.pick(dyeColor).defaultBlockState()),
							cushion.getX(),
							cushion.getY() + 0.2,
							cushion.getZ(),
							8,
							0.25,
							0.08,
							0.25,
							0.05
					);
					dyedAny = true;
				}
			}
			if (dyedAny) {
				level.playSound(null, targetPos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
				stack.shrink(1);
				return DispenseResult.success(stack);
			}
		}
		// Let the remaining vanilla or data-pack behaviors handle unused dye.
		return DispenseResult.failure();
	}
}
