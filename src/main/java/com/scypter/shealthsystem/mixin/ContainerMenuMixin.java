package com.scypter.shealthsystem.mixin;

import com.scypter.shealthsystem.event.Hardcore;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public abstract class ContainerMenuMixin {
    @Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
    private void shealth$swap(int slot, int button, ClickType type, Player p, CallbackInfo ci) {
        if (type == ClickType.SWAP && button >= 0 && button < 9 && Hardcore.locked(p, button)) ci.cancel();
    }
}
