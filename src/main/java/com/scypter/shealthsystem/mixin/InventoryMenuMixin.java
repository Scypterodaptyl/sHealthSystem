package com.scypter.shealthsystem.mixin;

import com.scypter.shealthsystem.gear.Gear;
import com.scypter.shealthsystem.gear.GearSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryMenu.class)
public abstract class InventoryMenuMixin extends AbstractContainerMenu {
    protected InventoryMenuMixin(MenuType<?> type, int id) { super(type, id); }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void shealth$gearSlots(Inventory inv, boolean active, Player owner, CallbackInfo ci) {
        this.addSlot(new GearSlot(owner, Gear.RIG, 8));
        this.addSlot(new GearSlot(owner, Gear.BACKPACK, 26));
    }
}
