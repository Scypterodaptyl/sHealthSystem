package com.scypter.shealthsystem.item;

import com.scypter.shealthsystem.body.BloodType;
import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

public class DiagnosticItem extends Item {
    private final boolean stethoscope;

    public DiagnosticItem(Properties props, boolean stethoscope) {
        super(props);
        this.stethoscope = stethoscope;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (stethoscope) {
            com.scypter.shealthsystem.event.Aid.examine(sp, sp, true);
            return InteractionResult.SUCCESS;
        }
        HealthData d = ModAttachments.get(sp);

        d.damage(hand == InteractionHand.MAIN_HAND ? com.scypter.shealthsystem.event.SurvivalHandler.armFor(sp, hand) : BodyPart.LEFT_ARM, 1f);
        d.bloodKnown = true;
        com.scypter.shealthsystem.event.Advancements.grant(sp, "blood_type");
        d.dirty = true;
        level.playSound(null, sp.blockPosition(), SoundEvents.BEEHIVE_SHEAR, SoundSource.PLAYERS, 0.5f, 1.6f);
        sp.displayClientMessage(Component.translatable("msg.shealthsystem.blood_tested", BloodType.name(d.bloodType)).withStyle(ChatFormatting.RED), true);
        if (!sp.getAbilities().instabuild) player.getItemInHand(hand).shrink(1);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!stethoscope || !(target instanceof Player)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp && target instanceof ServerPlayer other) com.scypter.shealthsystem.event.Aid.examine(sp, other, true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable(stethoscope ? "tooltip.shealthsystem.stethoscope" : "tooltip.shealthsystem.blood_test").withStyle(ChatFormatting.GRAY));
    }
}
