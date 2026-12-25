package dev.cushionsfixed.mixin;

import dev.cushionsfixed.CushionFallHelper;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	/**
	 * Bonus: Cushions actually cushion fall damage!
	 * 1 cushion = 50% reduction, 2 = 75%, 3 = 90%, 4+ = 100% immunity + gentle pillowy bounce.
	 */
	@ModifyVariable(method = "causeFallDamage", at = @At("HEAD"), ordinal = 0, argsOnly = true)
	private float cushionsfixed$cushionFallDamage(
			float damageMultiplier,
			double fallDistance,
			float originalMultiplier,
			DamageSource damageSource
	) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (fallDistance <= 0.0 || damageMultiplier <= 0.0F) {
			return damageMultiplier;
		}
		AABB bb = self.getBoundingBox();
		AABB feetBox = new AABB(bb.minX - 0.1, bb.minY - 0.9, bb.minZ - 0.1, bb.maxX + 0.1, bb.minY + 0.9, bb.maxZ + 0.1);
		List<Cushion> cushions = self.level().getEntitiesOfClass(Cushion.class, feetBox);
		if (cushions.isEmpty()) {
			return damageMultiplier;
		}
		int count = cushions.size();
		float factor = CushionFallHelper.damageMultiplierForCount(count);
		if (fallDistance >= 2.0) {
			Cushion first = cushions.getFirst();
			self.level().playSound(
					null,
					self.getX(),
					self.getY(),
					self.getZ(),
					SoundEvents.CUSHION_SIT,
					SoundSource.PLAYERS,
					0.9F,
					0.9F + Math.min(count, 4) * 0.08F
			);
			if (self.level() instanceof ServerLevel serverLevel) {
				serverLevel.sendParticles(
						new BlockParticleOption(ParticleTypes.BLOCK, Blocks.WOOL.pick(first.getColor()).defaultBlockState()),
						self.getX(),
						self.getY() + 0.15,
						self.getZ(),
						6 + Math.min(count, 4) * 3,
						0.3,
						0.05,
						0.3,
						0.06
				);
			}
		}
		double bounceY = CushionFallHelper.bounceVelocity(count, fallDistance, self.isSuppressingBounce());
		if (bounceY > 0.0) {
			Vec3 vel = self.getDeltaMovement();
			self.setDeltaMovement(vel.x, Math.max(vel.y, bounceY), vel.z);
			self.needsSync = true;
		}
		return damageMultiplier * factor;
	}
}
