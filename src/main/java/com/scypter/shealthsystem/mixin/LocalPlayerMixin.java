package com.scypter.shealthsystem.mixin;

import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.registry.ModAttachments;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Inject(method = "canStartSprinting", at = @At("HEAD"), cancellable = true)
    private void shealth$canStartSprinting(CallbackInfoReturnable<Boolean> cir) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (self.isCreative() || self.isSpectator()) return;
        HealthData d = self.getData(ModAttachments.HEALTH);
        if (!d.canSprint(self.getFoodData().getFoodLevel())) cir.setReturnValue(false);
    }
}
