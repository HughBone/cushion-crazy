package dev.cushionsfixed.mixin;

import com.mojang.serialization.Codec;
import dev.cushionsfixed.CushionAccess;
import dev.cushionsfixed.CushionPlacement;
import dev.cushionsfixed.CushionRedstone;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CushionItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Cushion.class)
public abstract class CushionMixin extends BlockAttachedEntity implements CushionAccess {
	@Unique
	private static final String TAG_GLOWING = "glowing";
	@Unique
	private static final String TAG_LAST_REDSTONE_SIGNAL = "last_redstone_signal";
	@Unique
	private static final int MAX_PISTON_CHAIN = 12;

	@Unique
	private static final EntityDataAccessor<Boolean> DATA_GLOWING = SynchedEntityData.defineId(
			Cushion.class,
			EntityDataSerializers.BOOLEAN
	);

	@Unique
	private static final ThreadLocal<Set<UUID>> PISTON_CHAIN_VISITED = ThreadLocal.withInitial(HashSet::new);

	@Unique
	private int cushionsfixed$lastRedstoneSignal = 0;

	@Unique
	private boolean cushionsfixed$pistonSnapPending = false;

	@Unique
	private long cushionsfixed$lastPistonMoveTick = Long.MIN_VALUE;

	protected CushionMixin(EntityType<? extends BlockAttachedEntity> entityType, Level level) {
		super(entityType, level);
	}

	@Shadow
	public abstract DyeColor getColor();

	@Shadow
	public abstract void setColor(DyeColor color);

	@Inject(method = "defineSynchedData", at = @At("TAIL"))
	private void cushionsfixed$defineSynchedData(SynchedEntityData.Builder builder, CallbackInfo ci) {
		builder.define(DATA_GLOWING, false);
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void cushionsfixed$addAdditionalSaveData(ValueOutput output, CallbackInfo ci) {
		output.store(TAG_GLOWING, Codec.BOOL, this.cushionsfixed$isGlowing());
		output.store(TAG_LAST_REDSTONE_SIGNAL, Codec.INT, this.cushionsfixed$lastRedstoneSignal);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void cushionsfixed$readAdditionalSaveData(ValueInput input, CallbackInfo ci) {
		this.cushionsfixed$setGlowing(input.read(TAG_GLOWING, Codec.BOOL).orElse(false));
		this.cushionsfixed$lastRedstoneSignal = input.read(TAG_LAST_REDSTONE_SIGNAL, Codec.INT).orElse(0);
	}

	/**
	 * Feature 3: Cushions never pop off blocks when support is removed or blocks are placed around them.
	 */
	@Inject(method = "survives", at = @At("HEAD"), cancellable = true)
	private void cushionsfixed$alwaysSurvive(CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(true);
	}

	@Inject(method = "setColor", at = @At("TAIL"))
	private void cushionsfixed$onColorChanged(DyeColor color, CallbackInfo ci) {
		Level level = this.level();
		if (level != null && !level.isClientSide() && this.isAlive()) {
			CushionRedstone.notifyComparators(level, this.blockPosition());
		}
	}

	@Inject(method = "dropItem", at = @At("TAIL"))
	private void cushionsfixed$onDropped(ServerLevel level, Entity breaker, CallbackInfo ci) {
		CushionRedstone.notifyComparators(level, this.blockPosition());
	}

	/**
	 * Handles:
	 * - Feature 1b: Right-click with any dye to recolor
	 * - Feature 2: Right-click with another cushion to stack directly on top
	 * - Bonus: Glow Ink Sac / Brush for backlit OLED mode
	 * - Bonus: Right-click while leading a mob to seat the mob on the cushion
	 * - Bonus: Sneak + empty hand to dismount a seated mob or rotate 90° clockwise
	 */
	@Inject(method = "interact", at = @At("HEAD"), cancellable = true)
	private void cushionsfixed$interact(
			Player player,
			InteractionHand hand,
			Vec3 location,
			CallbackInfoReturnable<InteractionResult> cir
	) {
		ItemStack stack = player.getItemInHand(hand);
		Level level = this.level();

		// 1. Direct cushion-on-cushion stacking
		if (stack.getItem() instanceof CushionItem) {
			double topY = Math.round(this.getBoundingBox().maxY * 16.0) / 16.0;
			double targetY = CushionPlacement.findAutoStackY(level, this.blockPosition().getX(), this.blockPosition().getZ(), topY);
			Vec3 spawnPos = new Vec3(this.getX(), targetY, this.getZ());
			if (level instanceof ServerLevel serverLevel) {
				Cushion placed = CushionPlacement.spawnCushion(serverLevel, stack, player, spawnPos, player.getYRot());
				cir.setReturnValue(placed != null ? InteractionResult.SUCCESS : InteractionResult.FAIL);
			} else {
				boolean ok = CushionPlacement.canPlaceAt(level, this.getType().getSpawnAABB(spawnPos));
				cir.setReturnValue(ok ? InteractionResult.SUCCESS : InteractionResult.FAIL);
			}
			return;
		}

		// 2. Right-click with dye to recolor
		DyeColor dyeColor = stack.get(DataComponents.DYE);
		if (dyeColor != null) {
			if (this.getColor() != dyeColor) {
				if (level instanceof ServerLevel serverLevel) {
					this.setColor(dyeColor);
					stack.consume(1, player);
					serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.DYE_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
					serverLevel.sendParticles(
							new BlockParticleOption(ParticleTypes.BLOCK, Blocks.WOOL.pick(dyeColor).defaultBlockState()),
							this.getX(),
							this.getY() + 0.2,
							this.getZ(),
							10,
							0.25,
							0.08,
							0.25,
							0.05
					);
					this.gameEvent(GameEvent.ENTITY_INTERACT, player);
				}
				cir.setReturnValue(InteractionResult.SUCCESS);
			} else {
				// Prevent accidentally sitting when painting a row with the same dye
				cir.setReturnValue(InteractionResult.CONSUME);
			}
			return;
		}

		// 3. Glow Ink Sac: enable fullbright backlit OLED mode (sneak + Glow Ink Sac toggles off)
		if (stack.is(Items.GLOW_INK_SAC)) {
			if (!this.cushionsfixed$isGlowing()) {
				if (level instanceof ServerLevel serverLevel) {
					this.cushionsfixed$setGlowing(true);
					stack.consume(1, player);
					serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.GLOW_INK_SAC_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
					serverLevel.sendParticles(ParticleTypes.GLOW, this.getX(), this.getY() + 0.2, this.getZ(), 10, 0.3, 0.1, 0.3, 0.02);
					this.gameEvent(GameEvent.ENTITY_INTERACT, player);
				}
				cir.setReturnValue(InteractionResult.SUCCESS);
				return;
			} else if (player.isSecondaryUseActive()) {
				if (level instanceof ServerLevel serverLevel) {
					this.cushionsfixed$setGlowing(false);
					serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 1.0F, 1.0F);
					this.gameEvent(GameEvent.ENTITY_INTERACT, player);
				}
				cir.setReturnValue(InteractionResult.SUCCESS);
				return;
			}
			cir.setReturnValue(InteractionResult.CONSUME);
			return;
		}

		// 4. Brush removes glow from a glowing cushion
		if (stack.is(Items.BRUSH) && this.cushionsfixed$isGlowing()) {
			if (level instanceof ServerLevel serverLevel) {
				this.cushionsfixed$setGlowing(false);
				serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 1.0F, 1.0F);
				this.gameEvent(GameEvent.ENTITY_INTERACT, player);
			}
			cir.setReturnValue(InteractionResult.SUCCESS);
			return;
		}

		// 5. Seat a leashed mob onto an empty cushion
		if (!this.isVehicle() && !player.isSecondaryUseActive()) {
			List<Leashable> leashed = Leashable.leashableInArea(
					level,
					this.position(),
					l -> l.getLeashHolder() == player
			);
			if (!leashed.isEmpty()) {
				for (Leashable leashable : leashed) {
					if (leashable instanceof Entity mob && mob != player && !mob.isPassenger()) {
						if (!level.isClientSide()) {
							leashable.dropLeash();
							mob.startRiding(this, true, true);
							this.playSound(SoundEvents.CUSHION_SIT, 1.0F, 1.0F);
						}
						cir.setReturnValue(InteractionResult.SUCCESS);
						return;
					}
				}
			}
		}

		// 6. Sneak + empty hand: dismount seated mob, or rotate cushion 90° clockwise
		if (player.isSecondaryUseActive() && stack.isEmpty()) {
			if (this.isVehicle()) {
				if (!level.isClientSide()) {
					this.ejectPassengers();
				}
				cir.setReturnValue(InteractionResult.SUCCESS);
				return;
			}
			if (!level.isClientSide()) {
				float nextRot = (this.getYRot() + 90.0F) % 360.0F;
				this.setYRot(nextRot);
				this.yRotO = nextRot;
				this.needsSync = true;
				this.playSound(SoundEvents.CUSHION_PLACE, 0.7F, 1.1F);
				this.gameEvent(GameEvent.ENTITY_INTERACT, player);
			}
			cir.setReturnValue(InteractionResult.SUCCESS);
		}
	}

	@Override
	public boolean cushionsfixed$isGlowing() {
		return this.entityData.get(DATA_GLOWING);
	}

	@Override
	public void cushionsfixed$setGlowing(boolean glowing) {
		this.entityData.set(DATA_GLOWING, glowing);
	}

	@Override
	public int cushionsfixed$getLastRedstoneSignal() {
		return this.cushionsfixed$lastRedstoneSignal;
	}

	@Override
	public void cushionsfixed$setLastRedstoneSignal(int signal) {
		this.cushionsfixed$lastRedstoneSignal = signal;
	}

	@Override
	public void cushionsfixed$moveByPiston(Vec3 delta) {
		if (delta.lengthSqr() <= 0.0 || this.isRemoved()) {
			return;
		}
		Set<UUID> visited = PISTON_CHAIN_VISITED.get();
		boolean isRoot = visited.isEmpty();
		if (visited.size() >= MAX_PISTON_CHAIN || !visited.add(this.getUUID())) {
			return;
		}
		try {
			BlockPos oldPos = this.blockPosition();
			double nx = this.getX() + delta.x;
			double ny = this.getY() + delta.y;
			double nz = this.getZ() + delta.z;
			this.setPos(nx, ny, nz);

			for (Entity passenger : this.getPassengers()) {
				this.positionRider(passenger);
			}

			Level level = this.level();
			if (level instanceof ServerLevel serverLevel) {
				this.cushionsfixed$pistonSnapPending = true;
				this.cushionsfixed$lastPistonMoveTick = serverLevel.getGameTime();

				// Chain-push up to 12 cushions in a row (pure cushion piston feed tapes!)
				List<Cushion> collided = serverLevel.getEntitiesOfClass(
						Cushion.class,
						this.getBoundingBox().deflate(0.02),
						other -> other != (Object) this && !visited.contains(other.getUUID())
				);
				for (Cushion other : collided) {
					if (other instanceof CushionAccess otherAccess) {
						otherAccess.cushionsfixed$moveByPiston(delta);
					}
				}

				BlockPos newPos = this.blockPosition();
				if (!oldPos.equals(newPos)) {
					CushionRedstone.notifyComparators(serverLevel, oldPos);
					CushionRedstone.notifyComparators(serverLevel, newPos);
				}
			}
		} finally {
			if (isRoot) {
				visited.clear();
			}
		}
	}

	@Override
	public void cushionsfixed$tickFixed() {
		if (!(this.level() instanceof ServerLevel serverLevel) || this.isRemoved()) {
			return;
		}

		// 1. Clean post-piston grid snapping once the piston finishes (wait >= 2 ticks because entities tick before block entities)
		if (this.cushionsfixed$pistonSnapPending
				&& serverLevel.getGameTime() - this.cushionsfixed$lastPistonMoveTick >= 2L) {
			this.cushionsfixed$pistonSnapPending = false;
			BlockPos oldPos = this.blockPosition();
			Vec3 snapped = CushionPlacement.snapToGrid(this.position());
			if (snapped.distanceToSqr(this.position()) > 1.0E-8) {
				this.setPos(snapped.x, snapped.y, snapped.z);
				for (Entity passenger : this.getPassengers()) {
					this.positionRider(passenger);
				}
			}
			BlockPos newPos = this.blockPosition();
			CushionRedstone.notifyComparators(serverLevel, oldPos);
			if (!oldPos.equals(newPos)) {
				CushionRedstone.notifyComparators(serverLevel, newPos);
			}
		}

		// 2. Feature 1a: Latched redstone pulse color control (signal 1..15 -> 15 colors)
		int signal = serverLevel.getBestOwnOrNeighbourSignal(this.blockPosition());
		DyeColor nextColor = CushionRedstone.applyPulse(this.getColor(), this.cushionsfixed$lastRedstoneSignal, signal);
		this.cushionsfixed$lastRedstoneSignal = signal;
		if (nextColor != this.getColor()) {
			this.setColor(nextColor);
		}
	}
}
