package com.scypter.shealthsystem.client;

import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.event.Afflictions;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = SHealthSystem.MODID, value = Dist.CLIENT)
public final class FoodTooltips {
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !Afflictions.isPerishable(event.getItemStack())) return;
        float f = Afflictions.freshness(mc.level, event.getItemStack(), mc.player);
        if (f < 0) return;
        Component c = f >= 1f ? Component.translatable("tooltip.shealthsystem.spoiled").withStyle(ChatFormatting.DARK_GREEN)
                : f >= 0.6f ? Component.translatable("tooltip.shealthsystem.stale").withStyle(ChatFormatting.GOLD)
                : Component.translatable("tooltip.shealthsystem.fresh").withStyle(ChatFormatting.GREEN);
        event.getToolTip().add(1, c);
    }

    private FoodTooltips() {}
}
