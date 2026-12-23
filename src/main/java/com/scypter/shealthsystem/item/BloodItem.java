package com.scypter.shealthsystem.item;

import com.scypter.shealthsystem.body.BloodType;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.event.SurvivalHandler;
import com.scypter.shealthsystem.registry.ModAttachments;
import com.scypter.shealthsystem.registry.ModComponents;
import com.scypter.shealthsystem.registry.ModItems;
import com.scypter.shealthsystem.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class BloodItem extends Item {
    public static final float DRAW = 20f;
    public static final float BAG_VOLUME = 30f;

    private static final Map<UUID, UUID> TARGETS = new ConcurrentHashMap<>();

    private final boolean filled;

    public BloodItem(Properties props, boolean filled) {
        super(props);
        this.filled = filled;
    }

    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.BOW; }
    @Override public int getUseDuration(ItemStack stack, LivingEntity e) { return filled ? 160 : 70; }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        TARGETS.remove(player.getUUID());
        if (!filled && ModAttachments.get(player).blood < 60f) {
            if (!level.isClientSide()) player.displayClientMessage(Component.translatable("msg.shealthsystem.too_little_blood_self").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        if (!level.isClientSide()) start(player);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player other) || !other.isAlive()) return InteractionResult.PASS;
        if (!filled && !other.isShiftKeyDown()) {
            if (!player.level().isClientSide()) player.displayClientMessage(Component.translatable("msg.shealthsystem.donor_must_crouch", other.getName()).withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        if (!player.level().isClientSide()) {
            TARGETS.put(player.getUUID(), other.getUUID());
            start(player);
            other.displayClientMessage(Component.translatable(filled ? "msg.shealthsystem.receiving_blood" : "msg.shealthsystem.donating_blood", player.getName()).withStyle(ChatFormatting.AQUA), true);
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    private static void start(Player p) {
        p.level().playSound(null, p.blockPosition(), ModSounds.INJECTOR.get(), SoundSource.PLAYERS, 0.8f, 0.9f);
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        TARGETS.remove(entity.getUUID());
        return false;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof ServerPlayer user)) return stack;
        UUID tid = TARGETS.remove(user.getUUID());
        ServerPlayer target = user;
        if (tid != null) {
            target = level.getServer().getPlayerList().getPlayer(tid);
            if (target == null || !target.isAlive() || target.distanceToSqr(user) > 16) {
                user.displayClientMessage(Component.translatable("msg.shealthsystem.target_moved").withStyle(ChatFormatting.GRAY), true);
                return stack;
            }
            if (!filled && !target.isShiftKeyDown()) {
                user.displayClientMessage(Component.translatable("msg.shealthsystem.donor_must_crouch", target.getName()).withStyle(ChatFormatting.GRAY), true);
                return stack;
            }
        }
        HealthData td = ModAttachments.get(target);
        boolean creative = user.getAbilities().instabuild;
        if (filled) {
            ModComponents.Blood b = stack.get(ModComponents.BLOOD.get());
            if (b == null) return stack;
            Transfusion.transfuse(target, b.type(), BAG_VOLUME, b.contaminated(), user);
            level.playSound(null, target.blockPosition(), ModSounds.TREAT_DONE.get(), SoundSource.PLAYERS, 0.7f, 1f);
            if (!creative) stack.shrink(1);
            return stack;
        }

        if (td.blood < 60f) {
            user.displayClientMessage(Component.translatable("msg.shealthsystem.too_little_blood", target.getName()).withStyle(ChatFormatting.GRAY), true);
            return stack;
        }
        td.blood -= DRAW;
        td.dirty = true;

        target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NAUSEA, 120, 0, false, false));
        if (target.getRandom().nextFloat() < 0.25f) SurvivalHandler.faint(target, td);
        ItemStack bag = new ItemStack(ModItems.BLOOD_BAG.get());
        bag.set(ModComponents.BLOOD.get(), new ModComponents.Blood(td.bloodType, target.getGameProfile().name(), td.zombieStage > 0));
        level.playSound(null, target.blockPosition(), ModSounds.TREAT_DONE.get(), SoundSource.PLAYERS, 0.7f, 1f);
        if (creative) { if (!user.getInventory().add(bag)) user.drop(bag, false); return stack; }
        stack.shrink(1);
        if (stack.isEmpty()) return bag;
        if (!user.getInventory().add(bag)) user.drop(bag, false);
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        if (filled) {
            ModComponents.Blood b = stack.get(ModComponents.BLOOD.get());
            if (b != null) {
                out.accept(Component.translatable("tooltip.shealthsystem.blood_group", BloodType.name(b.type())).withStyle(ChatFormatting.RED));
                out.accept(Component.translatable("tooltip.shealthsystem.blood_donor", b.donor()).withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
