package dev.anvilcraft.rg.dispenserextra.mixin;

import dev.anvilcraft.rg.dispenserextra.DispenserExtraServerRules;
import dev.anvilcraft.rg.dispenserextra.dispenser.AutoCraftingDropper;
import dev.anvilcraft.rg.dispenserextra.dispenser.ExtraDispenseBehaviors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DropperBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(DispenserBlock.class)
public abstract class DispenserBlockMixin {
    @Inject(method = "dispenseFrom", at = @At("HEAD"), cancellable = true)
    private void dispenserExtra$autoCraftingDropper(
        ServerLevel level,
        BlockState state,
        BlockPos pos,
        CallbackInfo ci
    ) {
        if ((Object) this instanceof DropperBlock && DispenserExtraServerRules.autoCraftingDropper) {
            if (AutoCraftingDropper.tryAutoCraft(level, state, pos)) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "getDispenseMethods", at = @At("RETURN"), cancellable = true)
    private void dispenserExtra$augmentBehaviors(
        ServerLevel level,
        ItemStack stack,
        CallbackInfoReturnable<List<DispenseBehavior>> cir
    ) {
        if (!((Object) this instanceof DropperBlock)) {
            List<DispenseBehavior> vanilla = cir.getReturnValue();
            List<DispenseBehavior> augmented = ExtraDispenseBehaviors.augment(level, stack, vanilla);
            if (augmented != vanilla) {
                cir.setReturnValue(augmented);
            }
        }
    }

    @Redirect(
        method = "dispenseFrom",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/core/dispenser/DispenseBehavior;dispense(Ljava/lang/Iterable;Lnet/minecraft/core/dispenser/BlockSource;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"
        )
    )
    private ItemStack dispenserExtra$noItemCost(
        Iterable<DispenseBehavior> behaviors,
        BlockSource source,
        ItemStack stack
    ) {
        boolean isDropper = (Object) this instanceof DropperBlock;
        boolean noCost = isDropper
            ? DispenserExtraServerRules.dropperNoItemCost
            : DispenserExtraServerRules.dispenserNoItemCost;
        if (noCost) {
            ItemStack copy = stack.copy();
            DispenseBehavior.dispense(behaviors, source, copy);
            return stack;
        }
        return DispenseBehavior.dispense(behaviors, source, stack);
    }
}
