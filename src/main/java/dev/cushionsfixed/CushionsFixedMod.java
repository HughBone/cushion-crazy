package dev.cushionsfixed;

import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.core.dispenser.OptionalDispenseItemBehavior;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CushionsFixedMod implements ModInitializer {
	public static final String MOD_ID = "cushions-fixed";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		registerDispenserBehaviors();
		LOGGER.info("Cushions Fixed initialized.");
	}

	private static void registerDispenserBehaviors() {
		// Dispensers can place cushions (auto-stacking if one is already present!)
		Items.CUSHION.forEach(cushionItem -> DispenserBlock.registerBehavior(cushionItem, new OptionalDispenseItemBehavior() {
			@Override
			protected ItemStack execute(BlockSource source, ItemStack stack) {
				ServerLevel level = source.level();
				Direction facing = source.state().getValue(DispenserBlock.FACING);
				BlockPos targetPos = source.pos().relative(facing);
				double y = CushionPlacement.findAutoStackY(level, targetPos.getX(), targetPos.getZ(), targetPos.getY());
				Vec3 spawnPos = new Vec3(targetPos.getX() + 0.5, y, targetPos.getZ() + 0.5);
				float yRot = facing.getAxis().isHorizontal() ? facing.toYRot() : 0.0F;
				Cushion placed = CushionPlacement.spawnCushion(level, stack, null, spawnPos, yRot);
				this.setSuccess(placed != null);
				return stack;
			}
		}));

		// Dispensers can dye cushions directly in front of them (falling back to existing behavior if none present)
		Items.DYE.forEach(dyeItem -> {
			DispenseItemBehavior fallback = DispenserBlock.DISPENSER_REGISTRY.getOrDefault(dyeItem, new DefaultDispenseItemBehavior());
			DispenserBlock.registerBehavior(dyeItem, (BlockSource source, ItemStack stack) -> {
				ServerLevel level = source.level();
				Direction facing = source.state().getValue(DispenserBlock.FACING);
				BlockPos targetPos = source.pos().relative(facing);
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
						return stack;
					}
				}
				return fallback.dispense(source, stack);
			});
		});
	}
}
