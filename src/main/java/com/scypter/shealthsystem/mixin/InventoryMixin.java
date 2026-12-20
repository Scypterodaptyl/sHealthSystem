package com.scypter.shealthsystem.mixin;

import com.scypter.shealthsystem.event.Hardcore;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
public abstract class InventoryMixin {
    @Shadow @Final public Player player;
    @Shadow @Final private NonNullList<ItemStack> items;
    @Shadow private int selected;
    @Shadow public abstract ItemStack getItem(int slot);

    @Inject(method = "getFreeSlot", at = @At("HEAD"), cancellable = true)
    private void shealth$free(CallbackInfoReturnable<Integer> cir) {
        for (int i = 0; i < items.size(); i++)
            if (items.get(i).isEmpty() && !Hardcore.locked(player, i)) { cir.setReturnValue(i); return; }
        cir.setReturnValue(-1);
    }

    @Inject(method = "getSlotWithRemainingSpace", at = @At("HEAD"), cancellable = true)
    private void shealth$space(ItemStack s, CallbackInfoReturnable<Integer> cir) {
        if (fits(selected, s)) { cir.setReturnValue(selected); return; }
        if (fits(40, s)) { cir.setReturnValue(40); return; }
        for (int i = 0; i < items.size(); i++) if (fits(i, s)) { cir.setReturnValue(i); return; }
        cir.setReturnValue(-1);
    }

    private boolean fits(int i, ItemStack s) {
        if (Hardcore.locked(player, i)) return false;
        ItemStack have = getItem(i);
        return !have.isEmpty() && ItemStack.isSameItemSameComponents(have, s) && have.isStackable() && have.getCount() < have.getMaxStackSize();
    }
}
