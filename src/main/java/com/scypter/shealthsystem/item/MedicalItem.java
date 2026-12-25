package com.scypter.shealthsystem.item;

import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.event.Environment;
import com.scypter.shealthsystem.registry.ModAttachments;
import com.scypter.shealthsystem.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

public class MedicalItem extends Item {
    public enum Anim { BANDAGE, TOURNIQUET, SPLINT, INJECT, PILLS, OINTMENT, MEDKIT, SURGERY, DRINK }

    public enum Kind {
        BANDAGE(40, Anim.BANDAGE, 0),
        TOURNIQUET(50, Anim.TOURNIQUET, 0),
        SPLINT(80, Anim.SPLINT, 0),
        MORPHINE(30, Anim.INJECT, 0),
        IBUPROFEN(25, Anim.PILLS, 0),
        ANALGIN(25, Anim.PILLS, 0),
        BALM(45, Anim.OINTMENT, 0),
        SURGICAL(300, Anim.SURGERY, 0),
        FIELD_SURGERY(200, Anim.SURGERY, 0),
        ANTISEPTIC(40, Anim.DRINK, 0),
        HERBAL_TEA(32, Anim.DRINK, 0),
        BOILED_WATER(32, Anim.DRINK, 0),
        ANTIBIOTICS(25, Anim.PILLS, 0),
        ADRENALINE(30, Anim.INJECT, 0),
        ANTIVIRAL(40, Anim.INJECT, 0),
        IV_BAG(160, Anim.INJECT, 0),
        SALINE(120, Anim.INJECT, 0),
        BURN_GEL(50, Anim.OINTMENT, 0),
        SCAR_OINTMENT(200, Anim.OINTMENT, 0),

        POCKET(40, Anim.MEDKIT, 100),
        CAR(60, Anim.MEDKIT, 220),
        IFAK(60, Anim.MEDKIT, 300),
        FIELD(60, Anim.MEDKIT, 400),
        TRAUMA(100, Anim.MEDKIT, 1800);

        public final int useTicks;
        public final Anim anim;
        public final int resource;

        Kind(int useTicks, Anim anim, int resource) {
            this.useTicks = useTicks;
            this.anim = anim;
            this.resource = resource;
        }

        public boolean isMedkit() { return resource > 0; }

        public boolean critical() { return this == TOURNIQUET || this == SURGICAL || this == FIELD_SURGERY || this == IV_BAG || this == SALINE; }

        public int noiseRadius() {
            return switch (anim) { case PILLS, DRINK, INJECT -> 8; case SURGERY -> 15; default -> 10; };
        }

        public float healPerUse() {
            return switch (this) { case POCKET -> 50; case CAR, IFAK -> 70; case FIELD -> 85; case TRAUMA -> 175; default -> 0; };
        }
        public boolean stopsLight() { return this == CAR || this == IFAK || this == FIELD || this == TRAUMA; }
        public boolean stopsHeavy() { return this == IFAK || this == FIELD || this == TRAUMA; }
        public boolean fixesFracture() { return this == TRAUMA; }
        public boolean targeted() {
            return switch (this) { case BANDAGE, TOURNIQUET, SPLINT, BURN_GEL, SCAR_OINTMENT, SURGICAL, FIELD_SURGERY, POCKET, CAR, IFAK, FIELD, TRAUMA -> true; default -> false; };
        }
    }

    public static final int COST_LIGHT = 30, COST_HEAVY = 100, COST_FRACTURE = 50;

    public final Kind kind;

    public MedicalItem(Properties props, Kind kind) {
        super(props);
        this.kind = kind;
    }

    public boolean canTreat(HealthData d, BodyPart p) {
        int i = p.ordinal();
        return switch (kind) {
            case BANDAGE -> d.lightBleed[i] || d.burn[i] || d.dirtyDressing(i);
            case SCAR_OINTMENT -> d.scarred(p) && d.scarHeal[i] <= 0;
            case BURN_GEL -> d.burn[i];
            case TOURNIQUET -> d.heavyBleed[i];
            case SPLINT -> d.fracture[i];
            case SURGICAL, FIELD_SURGERY -> !p.vital && d.blacked(p);
            case POCKET, CAR, IFAK, FIELD, TRAUMA -> !d.blacked(p) && (d.hp(p) < d.max(p)
                    || (kind.stopsLight() && (d.lightBleed[i] || d.dirtyDressing(i))) || (kind.stopsHeavy() && d.heavyBleed[i])
                    || (kind.fixesFracture() && d.fracture[i]));
            default -> true;
        };
    }

    public BodyPart findTarget(HealthData d) {
        if (!kind.targeted()) return BodyPart.THORAX;
        BodyPart best = null;
        int bestScore = Integer.MIN_VALUE;
        for (BodyPart p : BodyPart.VALUES) {
            if (!canTreat(d, p)) continue;
            int i = p.ordinal();
            int score = (int) (d.max(p) - d.hp(p));
            if (d.heavyBleed[i]) score += 10000;
            if (d.lightBleed[i]) score += 5000;
            if (d.fracture[i]) score += 2000;
            if (d.dirtyDressing(i)) score += 1000;
            if (kind == Kind.BANDAGE && d.burn[i] && !d.lightBleed[i] && !d.dirtyDressing(i)) score -= 20000;
            if (score > bestScore) { bestScore = score; best = p; }
        }
        return best;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return kind.anim == Anim.DRINK ? ItemUseAnimation.DRINK : ItemUseAnimation.NONE;
    }

    public int useTicks(Player p) {
        int t = kind.useTicks;
        HealthData d = ModAttachments.get(p);
        if (!d.painSuppressed() && (d.armImpaired(BodyPart.LEFT_ARM) || d.armImpaired(BodyPart.RIGHT_ARM))) t = (int) (t * 1.5f);
        return t;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return entity instanceof Player p ? useTicks(p) : kind.useTicks;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        HealthData d = ModAttachments.get(player);
        if (findTarget(d) == null) {
            if (!level.isClientSide()) player.displayClientMessage(Component.translatable("msg.shealthsystem.no_target").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        if (!level.isClientSide()) playStart(player);
        return InteractionResult.CONSUME;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!level.isClientSide() && entity instanceof Player p) loopSound(p, getUseDuration(stack, entity) - remaining);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player)) return stack;
        HealthData d = ModAttachments.get(player);
        BodyPart target = findTarget(d);
        if (target == null) return stack;
        return applyTo(player, stack, target);
    }

    public SoundEvent loopSoundEvent() {
        return switch (kind.anim) {
            case BANDAGE -> ModSounds.BANDAGE.get();
            case TOURNIQUET -> ModSounds.TOURNIQUET.get();
            case SPLINT -> ModSounds.SPLINT.get();
            case INJECT -> ModSounds.INJECTOR.get();
            case PILLS -> ModSounds.PILLS.get();
            case OINTMENT -> ModSounds.OINTMENT.get();
            case MEDKIT -> ModSounds.MEDKIT_USE.get();
            case SURGERY -> ModSounds.SURGERY.get();
            case DRINK -> ModSounds.DRINK.get();
        };
    }

    public void playStart(Player p) {
        SoundEvent s = kind.anim == Anim.MEDKIT ? ModSounds.MEDKIT_OPEN.get() : loopSoundEvent();
        p.level().playSound(null, p.blockPosition(), s, SoundSource.PLAYERS, kind.anim == Anim.SURGERY ? 2.5f : 0.9f, 1f);
    }

    public void loopSound(Player p, int elapsed) {
        int period = switch (kind.anim) { case SURGERY -> 20; case INJECT, PILLS -> 15; case DRINK -> 8; default -> 12; };
        if (elapsed > 0 && elapsed % period == 0) {
            float vol = kind.anim == Anim.SURGERY ? 3.0f : 0.8f;
            p.level().playSound(null, p.blockPosition(), loopSoundEvent(), SoundSource.PLAYERS, vol, 0.9f + p.getRandom().nextFloat() * 0.2f);
            if (p instanceof ServerPlayer sp && elapsed % (period * 2) == 0) com.scypter.shealthsystem.event.SurvivalHandler.alertMobs(sp, kind.noiseRadius());
            if (kind.anim == Anim.SURGERY && elapsed % 60 == 0)
                p.level().playSound(null, p.blockPosition(), ModSounds.PAIN.get(), SoundSource.PLAYERS, 1.2f, 0.95f + p.getRandom().nextFloat() * 0.1f);
        }
    }

    public ItemStack applyTo(ServerPlayer player, ItemStack stack, BodyPart target) {
        return applyTo(player, player, stack, target);
    }

    public ItemStack applyTo(ServerPlayer medic, ServerPlayer player, ItemStack stack, BodyPart target) {
        HealthData d = ModAttachments.get(player);
        if (!canTreat(d, target)) return stack;
        Level level = player.level();
        int i = target.ordinal();
        int used = 1;
        award(medic, player, d, i);
        switch (kind) {
            case BANDAGE -> {
                boolean change = !d.lightBleed[i] && d.dirtyDressing(i);
                if (d.burn[i] && !d.lightBleed[i] && !change) {

                    d.damage(target, 2f);
                    if (d.pendingInfectionTicks <= 0 && !d.infected) d.pendingInfectionTicks = 20 * 60;
                    player.displayClientMessage(Component.translatable("msg.shealthsystem.bandage_burn").withStyle(ChatFormatting.RED), true);
                } else {
                    if (com.scypter.shealthsystem.Config.dirtyBandages()) d.dress(i, !change);
                    else d.dressing[i] = d.woundTicks[i] = 0;
                    d.lightBleed[i] = false;
                    if (!change) d.heal(2f);
                }
            }
            case SCAR_OINTMENT -> d.scarHeal[i] = HealthData.SCAR_HEAL;
            case BURN_GEL -> { d.burn[i] = false; d.heal(3f); }
            case TOURNIQUET -> { d.heavyBleed[i] = false; d.freshWound[i] = 20 * 150; }
            case SPLINT -> d.fracture[i] = false;
            case MORPHINE -> painkiller(player, d, 300, 2f, 35f);
            case IBUPROFEN -> painkiller(player, d, 240, 1f, 20f);
            case ANALGIN -> painkiller(player, d, 180, 1f, 20f);
            case BALM -> { painkiller(player, d, 60, 0.4f, 8f); java.util.Arrays.fill(d.burn, false); }
            case ADRENALINE -> {
                if (d.inComa()) d.comaAdrenaline = true;
                d.stimTicks = Math.max(d.stimTicks, 20 * 60);
                d.legStamina = d.staminaCap();
                d.armStamina = 100f;
                d.legsExhausted = false;
                d.breathTicks = 0;
                d.toxicity += 30f;
                dose(d, 6f);
            }
            case SURGICAL, FIELD_SURGERY -> {
                float loss = kind == Kind.SURGICAL ? 0.30f : 0.20f;
                d.maxHp[i] = Math.max(1f, d.maxHp[i] * (1f - loss));
                d.hp[i] = Math.max(1f, d.maxHp[i] * (kind == Kind.SURGICAL ? 0.25f : 0.4f));
                d.fracture[i] = false;
                d.lightBleed[i] = d.heavyBleed[i] = false;
                d.dressing[i] = d.woundTicks[i] = 0;
                if (com.scypter.shealthsystem.Config.scars()) d.addScar(i);
                if (Environment.isUnsanitary(player) && level.random.nextFloat() < 0.45f * com.scypter.shealthsystem.Config.infection()) {
                    d.infected = true;
                    d.fever = true;
                    player.displayClientMessage(Component.translatable("msg.shealthsystem.surgery_infected").withStyle(ChatFormatting.RED), true);
                }
            }
            case ANTISEPTIC -> { d.infected = false; d.fever = false; d.pendingInfectionTicks = 0; }
            case ANTIBIOTICS -> {
                d.fever = false;
                d.infected = false;
                d.pendingInfectionTicks = 0;
                d.parasiteTicks = 0;
                if (d.zombieStage >= 3) player.displayClientMessage(Component.translatable("msg.shealthsystem.antibiotics_useless").withStyle(ChatFormatting.DARK_RED), true);
                else if (d.zombieStage > 0) { d.zombieStage = 0; d.zombieTicks = 0; }
                d.toxicity += 10f;
            }
            case ANTIVIRAL -> { d.zombieStage = 0; d.zombieTicks = 0; d.fever = false; }
            case IV_BAG -> Transfusion.transfuse(player, com.scypter.shealthsystem.body.BloodType.O_NEG, 45f, false, medic);
            case SALINE -> { d.blood = Math.min(100f, d.blood + 20f); d.hydration = Math.min(100f, d.hydration + 35f); }
            case HERBAL_TEA -> { d.hydration = Math.min(100f, d.hydration + 30f); d.stress = Math.max(0f, d.stress - 25f); d.dryMouthTicks = 0; }
            case BOILED_WATER -> { d.hydration = Math.min(100f, d.hydration + 40f); d.dryMouthTicks = 0; }
            case POCKET, CAR, IFAK, FIELD, TRAUMA -> used = applyMedkit(d, target, stack);
        }
        d.dirty = true;
        player.level().playSound(null, player.blockPosition(), ModSounds.TREAT_DONE.get(), SoundSource.PLAYERS, 0.7f, 1f);
        if (medic.getAbilities().instabuild) return stack;

        if (kind.isMedkit()) {
            int dmg = stack.getDamageValue() + used;
            if (dmg >= stack.getMaxDamage()) stack.shrink(1);
            else stack.setDamageValue(dmg);
            return stack;
        }
        stack.shrink(1);
        if (kind.anim == Anim.DRINK) {
            ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
            if (stack.isEmpty()) return bottle;
            if (!medic.getInventory().add(bottle)) medic.drop(bottle, false);
        }
        return stack;
    }

    private void award(ServerPlayer medic, ServerPlayer patient, HealthData d, int part) {
        String name = switch (kind) {
            case BANDAGE -> d.lightBleed[part] ? "bandage" : null;
            case TOURNIQUET -> "tourniquet";
            case SPLINT -> "splint";
            case BURN_GEL -> "burn";
            case SCAR_OINTMENT -> "scar";
            case SURGICAL, FIELD_SURGERY -> "surgery";
            case MORPHINE, IBUPROFEN, ANALGIN, BALM -> "painkiller";
            case BOILED_WATER -> "water";
            case ANTISEPTIC, ANTIBIOTICS -> d.infected || d.pendingInfectionTicks > 0 ? "infection" : null;
            case ANTIVIRAL -> d.zombieStage > 0 ? "virus" : null;
            default -> null;
        };
        if (name != null) com.scypter.shealthsystem.event.Advancements.grant(medic, name);
        if (medic != patient) com.scypter.shealthsystem.event.Advancements.grant(medic, "helper");
    }

    private static void painkiller(ServerPlayer player, HealthData d, int seconds, float tolGain, float tox) {
        float mul = Math.max(0.22f, 1f - 0.13f * d.tolerance);
        d.painkillerTicks = Math.max(d.painkillerTicks, Math.round(20 * seconds * mul));
        d.tolerance = Math.min(12f, d.tolerance + tolGain);
        d.toxicity += tox;
        dose(d, tox * 0.3f);
        if (mul < 0.6f) player.displayClientMessage(Component.translatable("msg.shealthsystem.tolerance").withStyle(ChatFormatting.GRAY), true);
    }

    public static void dose(HealthData d, float addict) {
        d.addiction = Math.min(100f, d.addiction + addict);
        d.sinceDose = 0;
    }

    private int applyMedkit(HealthData d, BodyPart p, ItemStack stack) {
        int left = stack.getMaxDamage() - stack.getDamageValue();
        int start = left;
        int i = p.ordinal();
        if (kind.stopsHeavy() && d.heavyBleed[i] && left >= COST_HEAVY) { d.heavyBleed[i] = false; left -= COST_HEAVY; }
        if (kind.stopsLight() && d.lightBleed[i] && left >= COST_LIGHT) { d.lightBleed[i] = false; left -= COST_LIGHT; }
        else if (kind.stopsLight() && d.dirtyDressing(i) && left >= COST_LIGHT) { d.dressing[i] = d.woundTicks[i] = 0; left -= COST_LIGHT; }
        if (kind.fixesFracture() && d.fracture[i] && left >= COST_FRACTURE) { d.fracture[i] = false; left -= COST_FRACTURE; }
        float heal = Math.min(Math.min(kind.healPerUse(), left), d.max(p) - d.hp(p));
        if (heal > 0) { d.hp[i] += heal; left -= (int) Math.ceil(heal); }
        return Math.max(1, start - left);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return kind.isMedkit();
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x40D060;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("tooltip.shealthsystem." + kind.name().toLowerCase()).withStyle(ChatFormatting.GRAY));
        if (kind.isMedkit()) {
            int left = stack.getMaxDamage() - stack.getDamageValue();
            out.accept(Component.translatable("tooltip.shealthsystem.resource", left, stack.getMaxDamage()).withStyle(ChatFormatting.GREEN));
        }
        out.accept(Component.translatable("tooltip.shealthsystem.use_time", String.format("%.1f", kind.useTicks / 20f)).withStyle(ChatFormatting.DARK_GRAY));
    }
}
