package com.scypter.shealthsystem.item;

import com.scypter.shealthsystem.body.BloodType;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.event.Environment;
import com.scypter.shealthsystem.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class Transfusion {

    public static void transfuse(ServerPlayer recipient, int donorType, float amount, boolean contaminated, ServerPlayer medic) {
        HealthData d = ModAttachments.get(recipient);
        var rnd = recipient.getRandom();
        if (BloodType.compatible(donorType, d.bloodType)) {
            d.blood = Math.min(100f, d.blood + amount);
            if (medic != null) com.scypter.shealthsystem.event.Advancements.grant(medic, "transfusion");

            if (rnd.nextFloat() < 0.07f) {
                d.reactionTicks = Math.max(d.reactionTicks, 20 * 45);
                d.reactionSevere = false;
                recipient.displayClientMessage(Component.translatable("msg.shealthsystem.transfusion_mild").withStyle(ChatFormatting.GOLD), true);
            }
        } else {

            d.blood = Math.max(1f, d.blood - 5f);
            d.reactionTicks = 20 * 60;
            d.reactionSevere = true;
            d.shockTicks = Math.max(d.shockTicks, 160);
            recipient.displayClientMessage(Component.translatable("msg.shealthsystem.transfusion_incompatible").withStyle(ChatFormatting.DARK_RED), false);
            if (medic != null && medic != recipient)
                medic.displayClientMessage(Component.translatable("msg.shealthsystem.transfusion_incompatible_medic", recipient.getName()).withStyle(ChatFormatting.DARK_RED), false);
        }

        if (contaminated && d.zombieStage == 0) {
            d.zombieStage = 1;
            d.zombieTicks = 20 * 60 * (4 + rnd.nextInt(4));
        }
        if (Environment.isUnsanitary(recipient) && !d.infected && d.pendingInfectionTicks <= 0 && rnd.nextFloat() < 0.25f * com.scypter.shealthsystem.Config.infection())
            d.pendingInfectionTicks = 20 * 60;
        d.hydration = Math.min(100f, d.hydration + 5f);
        d.dirty = true;
    }

    private Transfusion() {}
}
