package dev.cushionsfixed.mixin;

import dev.cushionsfixed.CushionDispenseBehavior;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CushionItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DispenserBlock.class)
public abstract class DispenserBlockMixin {
	@Inject(method = "getDispenseMethods", at = @At("RETURN"), cancellable = true)
	private void cushionsfixed$prependBehavior(ServerLevel level, ItemStack stack,
			CallbackInfoReturnable<List<DispenseBehavior>> cir) {
		if (stack.getItem() instanceof CushionItem || stack.has(DataComponents.DYE)) {
			var behaviors = new ArrayList<>(cir.getReturnValue());
			behaviors.addFirst(CushionDispenseBehavior.INSTANCE);
			cir.setReturnValue(behaviors);
		}
	}
}
