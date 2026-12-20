package com.scypter.shealthsystem.mixin;

import com.scypter.shealthsystem.event.Hardcore;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Slot.class)
public abstract class SlotMixin {
    @Shadow @Final public Container container;
    @Shadow public abstract int getContainerSlot();

    private boolean shealth$locked() {
        return container instanceof Inventory inv && Hardcore.locked(inv.player, getContainerSlot());
    }

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void shealth$mayPlace(ItemStack s, CallbackInfoReturnable<Boolean> cir) {
        if (shealth$locked()) cir.setReturnValue(false);
    }

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void shealth$mayPickup(Player p, CallbackInfoReturnable<Boolean> cir) {
        if (shealth$locked()) cir.setReturnValue(false);
    }

    @Inject(method = "isHighlightable", at = @At("HEAD"), cancellable = true)
    private void shealth$highlight(CallbackInfoReturnable<Boolean> cir) {
        if (shealth$locked()) cir.setReturnValue(false);
    }
}
