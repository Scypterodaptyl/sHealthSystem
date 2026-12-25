package com.scypter.shealthsystem.event;

import com.scypter.shealthsystem.Config;
import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.body.WeightZone;
import com.scypter.shealthsystem.registry.ModAttachments;
import com.scypter.shealthsystem.registry.ModDamageTypes;
import com.scypter.shealthsystem.registry.ModSounds;
import net.minecraft.util.Mth;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = SHealthSystem.MODID)
public final class SurvivalHandler {
    private static final Identifier SPEED_ID = SHealthSystem.id("body_speed");
    private static final Identifier NO_SPRINT_ID = SHealthSystem.id("no_sprint");
    private static final Identifier JUMP_ID = SHealthSystem.id("body_jump");
    private static final Identifier ATTACK_ID = SHealthSystem.id("body_attack_speed");

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.isAlive() || player.isSpectator()) return;
        HealthData d = ModAttachments.get(player);
        ServerLevel level = player.level();

        if (d.pendingDeath && !player.isCreative() && Hardcore.tryComa(player, d)) {
            d.pendingDeath = false;
            syncIfDirty(player, d);
            return;
        }
        if (d.pendingDeath) {
            d.pendingDeath = false;
            var key = d.deathCause == 1 ? ModDamageTypes.ZOMBIE_VIRUS : d.deathCause == 2 ? ModDamageTypes.BLOOD_LOSS
                    : d.blacked(BodyPart.HEAD) || d.blacked(BodyPart.THORAX) ? ModDamageTypes.FATAL_WOUND : ModDamageTypes.LIMB_FAILURE;
            d.deathCause = 0;
            player.hurtServer(level, ModDamageTypes.source(level, key), Float.MAX_VALUE);
            return;
        }
        if (player.isCreative()) {
            applyModifiers(player, new HealthData());
            syncIfDirty(player, d);
            return;
        }

        if (Hardcore.tickComa(player, d)) {
            applyModifiers(player, d);
            syncIfDirty(player, d);
            return;
        }

        long t = player.tickCount;
        int food = player.getFoodData().getFoodLevel();
        var rnd = player.getRandom();
        boolean dead = false;

        d.painkillerTicks = dec(d.painkillerTicks);
        d.concussionTicks = dec(d.concussionTicks);
        d.tinnitusTicks = dec(d.tinnitusTicks);
        d.dryMouthTicks = dec(d.dryMouthTicks);
        d.postShockTicks = dec(d.postShockTicks);
        if (d.shockTicks > 0 && --d.shockTicks == 0) d.postShockTicks = 300;
        for (int i = 0; i < HealthData.N; i++) d.freshWound[i] = dec(d.freshWound[i]);
        if (d.pendingInfectionTicks > 0 && --d.pendingInfectionTicks == 0) {
            d.infected = true;
            d.dirty = true;
        }
        for (BodyPart part : BodyPart.VALUES) {
            int i = part.ordinal();
            if (d.scarHeal[i] > 0 && --d.scarHeal[i] == 0) {
                d.healScar(part);
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.shealthsystem.scar_healed", net.minecraft.network.chat.Component.translatable("part.shealthsystem." + part.id)).withStyle(net.minecraft.ChatFormatting.GREEN), false);
            }
            if (d.dressing[i] > 0 && t % 20 == 0) tickDressing(player, d, part);
        }
        if (d.bloodType < 0) { d.bloodType = com.scypter.shealthsystem.body.BloodType.random(rnd); d.dirty = true; }

        if (d.reactionTicks > 0) {
            d.reactionTicks--;
            if (t % 40 == 0) {
                if (d.reactionSevere) {
                    dead |= d.damage(BodyPart.THORAX, 1.2f) | d.damage(BodyPart.STOMACH, 1.5f);
                    d.blood = Math.max(0f, d.blood - 0.6f);
                    player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, false, false));
                    if (rnd.nextFloat() < 0.1f) faint(player, d);
                } else d.stress = clamp100(d.stress + 1f);
            }
            if (d.reactionTicks == 0) d.reactionSevere = false;
        }

        d.toxicity = Math.max(0f, d.toxicity - 0.012f);
        d.tolerance = Math.max(0f, d.tolerance - 1f / 12000f);
        d.stimTicks = dec(d.stimTicks);
        if (t % 20 == 0) d.dirty |= d.toxicity > 0;
        if (d.overdosed()) {
            if (t % 40 == 0) {
                d.hydration = Math.max(0, d.hydration - 1.5f);
                player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0, false, false));
                if (rnd.nextFloat() < 0.06f + (d.toxicity - HealthData.OVERDOSE) / 400f) faint(player, d);
                if (d.toxicity > 100f) dead |= d.damage(BodyPart.THORAX, 2f);
            }
        }

        if (t % 20 == 0) {
            boolean bad = Environment.badAir(player);
            if (bad != d.badAir) { d.badAir = bad; d.dirty = true; }
            if (bad && rnd.nextFloat() < 0.05f) cough(player);

            if (bad && d.anyBleeding() && !d.infected && d.pendingInfectionTicks <= 0 && rnd.nextFloat() < 0.01f * Config.infection()) d.pendingInfectionTicks = 20 * 60;
        }

        if (player.isSleeping()) d.awakeTicks = Math.max(0, d.awakeTicks - 400);
        else d.awakeTicks++;
        if (t % 200 == 0) d.dirty = true;

        if (d.poisonTicks > 0) {
            d.poisonTicks--;
            if (t % 240 == 0) {
                level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1.2f, 0.55f);
                level.sendParticles(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM, new ItemStack(Items.ROTTEN_FLESH)),
                        player.getX(), player.getEyeY() - 0.2, player.getZ(), 12, 0.15, 0.1, 0.15, 0.08);
                d.hydration = Math.max(0, d.hydration - 8f);
                player.getFoodData().setFoodLevel(Math.max(0, player.getFoodData().getFoodLevel() - 2));
                dead |= d.damage(BodyPart.STOMACH, 3f);
                player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1, false, false));
            }
        }

        if (d.zombieStage > 0) {
            if (--d.zombieTicks <= 0) {
                if (d.zombieStage >= 3) { d.deathCause = 1; dead = true; }
                else {
                    d.zombieStage++;
                    d.zombieTicks = d.zombieStage == 2 ? 20 * 60 * 10 : 20 * 60 * 6;
                    d.dirty = true;
                    if (d.zombieStage == 3) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.shealthsystem.virus_terminal").withStyle(net.minecraft.ChatFormatting.DARK_RED), false);
                }
            }
            if (d.zombieStage == 1 && t % 20 == 0) d.stress = clamp100(d.stress + 0.3f);
            if (d.zombieStage >= 2 && t % 400 == 0) {
                level.playSound(null, player.blockPosition(), ModSounds.COUGH.get(), SoundSource.PLAYERS, 2.0f, 0.95f);
                alertMobs(player, 16);
            }
            if (d.zombieStage >= 3) {
                if (t % 100 == 0) dead |= d.disperse(1.5f * HealthData.N);
                if (t % 20 == 0 && rnd.nextFloat() < 0.04f) faint(player, d);
            }
        }

        if (d.parasiteTicks > 0 && t % 200 == 0) d.hydration = Math.max(0, d.hydration - 0.8f);

        if (t % 20 == 0) {
            float bleed = Config.bleeding();
            for (BodyPart p : BodyPart.VALUES) {
                int i = p.ordinal();
                if (d.heavyBleed[i]) { dead |= d.damage(p, 1.2f * bleed); d.blood -= 0.7f * bleed; }
                else if (d.lightBleed[i]) { if (t % 60 == 0) dead |= d.damage(p, bleed); d.blood -= 0.12f * bleed; }
            }

            if (!d.anyBleeding() && food > 6 && d.hydration > 25f) d.blood += 0.25f;
            d.blood = clamp100(d.blood);
            if (d.blood <= 0f) { d.deathCause = 2; dead = true; }

            if (d.blood < 45f && player.isSprinting() && rnd.nextFloat() < (45f - d.blood) / 200f) faint(player, d);

            if (d.anyArrow() && player.getKnownMovement().horizontalDistanceSqr() > 0.001 && t % 100 == 0) {
                for (BodyPart p : BodyPart.VALUES) if (d.arrows[p.ordinal()] > 0) dead |= d.damage(p, 0.5f * d.arrows[p.ordinal()]);
            }
            if (d.anyBleeding() && t % 100 == 0) level.sendParticles(net.minecraft.core.particles.ParticleTypes.DAMAGE_INDICATOR,
                    player.getX(), player.getY() + 0.5, player.getZ(), 2, 0.2, 0.2, 0.2, 0);
        }

        if (player.isSprinting() && t % 20 == 0) {
            for (int i = 0; i < HealthData.N; i++)
                if (d.freshWound[i] > 0 && rnd.nextFloat() < 0.06f) { d.heavyBleed[i] = true; d.freshWound[i] = 0; d.dirty = true; }
        }

        if (d.painkillerTicks > 0 && t % 80 == 0) {
            dead |= d.disperse(1f);
            d.hydration = Math.max(0, d.hydration - 1f);
        }

        float thirstRate = 0.0012f * Config.thirst();
        if (player.isSprinting()) thirstRate *= 2.5f;
        if (d.dryMouthTicks > 0) thirstRate *= 2f;
        if (d.fever) thirstRate *= 1.8f;
        if (d.zombieStage >= 1) thirstRate *= d.zombieStage >= 2 ? 1.6f : 1.2f;
        if (level.dimension() == net.minecraft.world.level.Level.NETHER) thirstRate *= 2.5f;
        if (d.overdosed()) thirstRate *= 2f;
        if (level.dimension() != net.minecraft.world.level.Level.NETHER && level.getBiome(player.blockPosition()).value().getBaseTemperature() > 1.5f) thirstRate *= 1.5f;
        d.hydration = Math.max(0f, d.hydration - thirstRate);
        if (d.hydration <= 0f && t % 60 == 0) dead |= d.disperse(HealthData.N * 0.5f);

        if (food <= 0) {
            d.starveTicks++;
            if (t % 100 == 0) {
                float perLimb = Math.min(3f, 1f + d.starveTicks / 2400f);
                dead |= d.disperse(perLimb * HealthData.N);
            }
        } else d.starveTicks = 0;

        if (t % 20 == 0) {
            float w = Environment.inventoryWeight(player) + Hardcore.wetWeight(player, d);
            if (Math.abs(w - d.weight) > 0.05f) { d.weight = w; d.dirty = true; }
        }
        WeightZone zone = d.weightZone();

        float weightMul = zone == WeightZone.RED ? 2.2f : zone == WeightZone.YELLOW ? 1.5f : 1f;
        if (d.dryMouthTicks > 0) weightMul *= 1.25f;
        weightMul *= 1f + d.stress / 200f;
        if (Environment.hot(player)) weightMul *= 1f + 0.12f * Environment.heavyArmor(player);
        if (d.stimTicks > 0) weightMul *= 0.1f;
        boolean moving = player.getKnownMovement().horizontalDistanceSqr() > 0.0004;
        if (player.isSprinting()) d.legStamina -= 0.7f * weightMul;
        else if (player.isCrouching() && moving) d.legStamina -= 0.08f * weightMul;
        else {
            float regen = d.legsExhausted ? 0.13f : 0.22f;
            if (food <= 6) regen = 0;
            if (zone == WeightZone.RED && moving) regen = 0;
            if (d.hydration < 25f) regen *= 0.5f;
            if (d.zombieStage >= 2) regen *= 0.6f;
            if (d.blood < 30f) regen *= 0.5f;
            if (d.breathTicks > 0) regen = 0;
            d.legStamina += regen;
        }
        d.legStamina = Math.max(0f, Math.min(d.staminaCap(), d.legStamina));
        if (d.breathTicks > 0) d.breathTicks--;
        if (d.legStamina <= 0f && !d.legsExhausted) { d.legsExhausted = true; d.breathTicks = 110; d.dirty = true; }
        if (d.legsExhausted && d.legStamina >= Math.min(30f, d.staminaCap() - 5f)) { d.legsExhausted = false; d.dirty = true; }

        if (d.legsExhausted && d.breathSoundTicks-- <= 0) {
            level.playSound(null, player.blockPosition(), ModSounds.BREATH.get(), SoundSource.PLAYERS, 0.8f, 1f);
            d.breathSoundTicks = 175;
        }
        if (!d.legsExhausted) d.breathSoundTicks = 0;

        ItemStack using = player.getUseItem();
        if (player.isUsingItem()) {
            var anim = using.getUseAnimation();
            if (anim == ItemUseAnimation.BOW || anim == ItemUseAnimation.CROSSBOW || anim == ItemUseAnimation.SPEAR || anim == ItemUseAnimation.TRIDENT) d.armStamina -= 0.5f * weightMul;

        } else if (!player.isSprinting()) {
            d.armStamina += food <= 6 ? 0.1f : 0.5f;
        }
        d.armStamina = clamp100(d.armStamina);
        if (Config.hardNights()) d.armStamina = Math.min(d.armStamina, 100f - 40f * d.fatigue());

        if (player.isBlocking()) {
            BodyPart shieldArm = armFor(player, player.getUsedItemHand());
            boolean weak = d.armStamina <= 0f || (!d.painSuppressed() && d.armImpaired(shieldArm));
            if (weak && (d.armStamina <= 0f || rnd.nextFloat() < 0.02f)) {
                player.stopUsingItem();
                player.getCooldowns().addCooldown(using, 60);
            }
        }

        if (t % 20 == 0) {
            int hostiles = level.getEntitiesOfClass(Mob.class, new AABB(player.blockPosition()).inflate(12), m -> m instanceof Enemy && m.isAlive()).size();
            float delta = -0.8f;
            if (hostiles > 0) delta = 0.6f * Math.min(hostiles, 6);
            if (Environment.isDark(player)) delta += 0.4f;
            if (d.totalHp() / d.totalMax() < 0.45f) delta += 0.6f;
            if (player.isSleeping() || (hostiles == 0 && !Environment.isDark(player) && player.isCrouching())) delta -= 2f;
            d.stress = clamp100(d.stress + delta);
            if (d.stress > 70 && t % 60 == 0) level.playSound(null, player.blockPosition(), ModSounds.BREATH.get(), SoundSource.PLAYERS, 0.6f, 1.0f);
        }

        if (d.infected && t % 300 == 0) {
            level.playSound(null, player.blockPosition(), ModSounds.COUGH.get(), SoundSource.PLAYERS, 1.2f, 1f);
            if (d.fever) dead |= d.disperse(2f);
        }

        if (d.frac(BodyPart.STOMACH) < 0.3f && t % 160 == 0 && rnd.nextFloat() < 0.7f) {
            level.playSound(null, player.blockPosition(), ModSounds.GROAN.get(), SoundSource.PLAYERS, 4.0f, 1f);
            alertMobs(player, 24);
        }

        if (d.postShockTicks > 0 && t % 40 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, false, false));
            player.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 60, 0, false, false));
        }

        if (dead || d.vitalDead()) {
            d.pendingDeath = true;
        } else if (d.dirty) {
            DamageHandler.syncVanillaHealth(player, d);
        }

        tickTreatment(player, d);

        if (!d.canSprint(food) && player.isSprinting() && t % 10 == 0) d.dirty = true;
        applyModifiers(player, d);
        syncIfDirty(player, d);
    }

    private static void tickDressing(ServerPlayer player, HealthData d, BodyPart part) {
        int i = part.ordinal();
        if (!Config.dirtyBandages()) { d.dressing[i] = d.woundTicks[i] = 0; d.dirty = true; return; }
        if (!d.dirtyDressing(i)) {
            boolean messy = d.wetness > 60f || Environment.isUnsanitary(player);
            d.dressing[i] += messy ? 40 : 20;
            if (!d.lightBleed[i] && !d.heavyBleed[i]) d.woundTicks[i] -= 20;
            if (d.woundTicks[i] <= 0) { d.dressing[i] = d.woundTicks[i] = 0; d.dirty = true; return; }
            if (d.dirtyDressing(i)) {
                d.dirty = true;
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.shealthsystem.dirty_bandage", net.minecraft.network.chat.Component.translatable("part.shealthsystem." + part.id)).withStyle(net.minecraft.ChatFormatting.GOLD), true);
            }
        } else if (!d.infected && d.pendingInfectionTicks <= 0 && player.getRandom().nextFloat() < 0.005f * Config.infection()) {
            d.pendingInfectionTicks = 20 * 60;
            d.dirty = true;
        }
    }

    private static void tickTreatment(ServerPlayer player, HealthData d) {
        if (d.treatSlot != -1 && d.treatCritical) {
            int sel = player.getInventory().getSelectedSlot();
            if (d.treatHotbar < 0) d.treatHotbar = sel;
            else if (d.treatHotbar != sel) { fumble(player, d); return; }
        }
        if (d.treatTarget != null) { Aid.tickTreatment(player, d); return; }
        if (d.treatSlot == ARROW_SLOT) { tickExtraction(player, d); return; }
        if (d.treatSlot < 0) return;
        var stack = player.getInventory().getItem(d.treatSlot);
        if (!(stack.getItem() instanceof com.scypter.shealthsystem.item.MedicalItem med) || med != d.treatItem || d.treatPart < 0
                || player.isSprinting() || player.isUsingItem()
                || !med.canTreat(d, BodyPart.VALUES[d.treatPart])) {
            com.scypter.shealthsystem.network.TreatPayload.cancel(d);
            return;
        }
        med.loopSound(player, d.treatTotal - d.treatTicks);
        if (--d.treatTicks <= 0) {
            ItemStack result = med.applyTo(player, stack, BodyPart.VALUES[d.treatPart]);
            if (result != stack) player.getInventory().setItem(d.treatSlot, result);
            com.scypter.shealthsystem.network.TreatPayload.cancel(d);
            DamageHandler.syncVanillaHealth(player, d);
        }
        if (d.treatTicks % 5 == 0) d.dirty = true;
    }

    public static final int ARROW_SLOT = -2;

    private static void tickExtraction(ServerPlayer player, HealthData d) {
        if (d.treatPart < 0 || d.arrows[d.treatPart] <= 0 || player.isSprinting() || player.isUsingItem()) {
            com.scypter.shealthsystem.network.TreatPayload.cancel(d);
            return;
        }

        float turn = Math.abs(Mth.wrapDegrees(player.getYRot() - d.lastYaw)) + Math.abs(player.getXRot() - d.lastPitch);
        d.lastYaw = player.getYRot();
        d.lastPitch = player.getXRot();
        boolean weakArms = !d.painSuppressed() && (d.armImpaired(BodyPart.LEFT_ARM) || d.armImpaired(BodyPart.RIGHT_ARM));

        if (d.pulling) {
            d.restTicks = 0;
            d.holdTicks++;
            d.tension += (weakArms ? 2.2f : 1.6f) * (d.painSuppressed() ? 0.6f : 1f) + Math.min(12f, turn * 0.6f);
            d.pullProgress += Math.min(1f, d.holdTicks / 20f);
            if (d.treatTicks % 12 == 0)
                player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.6f, 0.6f + d.tension / 200f);
        } else {
            d.holdTicks = 0;
            if (++d.restTicks > 12) d.tension = Math.max(0f, d.tension - 2.5f);
            d.dirty |= player.tickCount % 4 == 0;
            return;
        }
        if (d.tension >= 100f) {

            BodyPart p = BodyPart.VALUES[d.treatPart];
            boolean died = d.damage(p, 2f);
            if (player.getRandom().nextFloat() < 0.5f) d.lightBleed[d.treatPart] = true;
            if (player.getRandom().nextFloat() < 0.15f) d.heavyBleed[d.treatPart] = true;
            d.stress = Math.min(100f, d.stress + 15f);
            d.tension = 30f;
            d.pulling = false;
            d.treatTicks = Math.min(d.treatTotal, d.treatTicks + 15);
            player.level().playSound(null, player.blockPosition(), ModSounds.PAIN.get(), SoundSource.PLAYERS, 1f, 1f);
            com.scypter.shealthsystem.network.ModNetwork.fx(player, com.scypter.shealthsystem.network.ScreenFxPayload.COUGH, 6);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.shealthsystem.arrow_tear").withStyle(net.minecraft.ChatFormatting.RED), true);
            d.dirty = true;
            if (died || d.vitalDead()) { com.scypter.shealthsystem.network.TreatPayload.cancel(d); d.pendingDeath = true; }
            return;
        }
        if (d.pullProgress < 1f) { d.dirty |= player.tickCount % 4 == 0; return; }
        d.pullProgress -= 1f;
        if (--d.treatTicks <= 0) {
            BodyPart p = BodyPart.VALUES[d.treatPart];
            d.arrows[d.treatPart]--;
            Advancements.grant(player, "arrow");
            boolean died = d.damage(p, 4f);
            if (player.getRandom().nextFloat() < 0.6f) d.lightBleed[d.treatPart] = true;
            player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1f, 0.7f);
            player.level().playSound(null, player.blockPosition(), ModSounds.PAIN.get(), SoundSource.PLAYERS, 0.9f, 1f);
            if (player.getRandom().nextFloat() < 0.5f) {
                ItemStack arrow = new ItemStack(Items.ARROW);
                if (!player.getInventory().add(arrow)) player.drop(arrow, false);
            }
            com.scypter.shealthsystem.network.TreatPayload.cancel(d);
            if (died || d.vitalDead()) d.pendingDeath = true;
            else DamageHandler.syncVanillaHealth(player, d);
        }
        if (d.treatTicks % 5 == 0) d.dirty = true;
    }

    public static void fumble(ServerPlayer player, HealthData d) {
        com.scypter.shealthsystem.network.TreatPayload.cancel(d);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 0.8f, 0.7f);
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.shealthsystem.fumbled").withStyle(net.minecraft.ChatFormatting.GOLD), true);
    }

    public static void faint(ServerPlayer player, HealthData d) {
        com.scypter.shealthsystem.network.ModNetwork.fx(player, com.scypter.shealthsystem.network.ScreenFxPayload.FAINT, 50);
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 3, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, false, false));
        player.setSprinting(false);
        d.legStamina = Math.max(0f, d.legStamina - 25f);
        d.dirty = true;
    }

    public static void cough(ServerPlayer player) {
        player.level().playSound(null, player.blockPosition(), ModSounds.COUGH.get(), SoundSource.PLAYERS, 1.6f, 1f);
        alertMobs(player, 16);
        com.scypter.shealthsystem.network.ModNetwork.fx(player, com.scypter.shealthsystem.network.ScreenFxPayload.COUGH, 18);
        if (player.isUsingItem() && player.getUseItem().getUseAnimation() == ItemUseAnimation.BOW) player.releaseUsingItem();
    }

    public static void alertMobs(ServerPlayer player, double radius) {
        for (Mob m : player.level().getEntitiesOfClass(Mob.class, new AABB(player.blockPosition()).inflate(radius), m -> m instanceof Enemy)) {
            if (m.getTarget() == null) m.setTarget(player);
        }
    }

    private static void syncIfDirty(ServerPlayer player, HealthData d) {
        if (d.dirty || player.tickCount % 10 == 0) {
            d.dirty = false;
            player.syncData(ModAttachments.HEALTH);
        }
    }

    public static BodyPart armFor(Player p, InteractionHand hand) {
        boolean rightMain = p.getMainArm() == HumanoidArm.RIGHT;
        boolean main = hand == InteractionHand.MAIN_HAND;
        return (main == rightMain) ? BodyPart.RIGHT_ARM : BodyPart.LEFT_ARM;
    }

    public static void applyModifiers(Player player, HealthData d) {
        double speed = 0;
        int legs = d.impairedLegs();
        if (legs >= 2) speed -= 0.25;
        else if (legs == 1) speed -= d.painSuppressed() ? 0.15 : 0.35;
        else for (BodyPart leg : new BodyPart[]{BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG})
            if (d.frac(leg) < 0.5f) speed -= 0.08;
        if (d.legsExhausted) speed -= 0.2;
        if (d.dragTarget != null) speed -= 0.4;
        if (d.treatSlot != -1) speed -= d.treatCritical ? 0.7 : 0.5;
        if (d.inComa()) speed = -1;
        if (d.weightZone() == WeightZone.RED) speed -= 0.15;
        else if (d.weightZone() == WeightZone.YELLOW) speed -= 0.05;
        set(player.getAttribute(Attributes.MOVEMENT_SPEED), SPEED_ID, speed);

        boolean noSprint = !player.isCreative() && !d.canSprint(player.getFoodData().getFoodLevel()) && player.isSprinting();
        set(player.getAttribute(Attributes.MOVEMENT_SPEED), NO_SPRINT_ID, noSprint ? 1.0 / 1.3 - 1.0 : 0);
        boolean lockJump = !d.canJump() || d.criticalTreatment() || criticalUse(player);
        set(player.getAttribute(Attributes.JUMP_STRENGTH), JUMP_ID, lockJump ? -1.0 : 0);

        BodyPart main = armFor(player, InteractionHand.MAIN_HAND);
        double atk = 0;
        if (!d.painSuppressed() && d.armImpaired(main)) atk -= 0.35;
        if (d.armStamina < 10f) atk -= 0.2;
        set(player.getAttribute(Attributes.ATTACK_SPEED), ATTACK_ID, atk);
    }

    public static boolean criticalUse(Player p) {
        if (!p.isUsingItem()) return false;
        var item = p.getUseItem().getItem();
        return item instanceof com.scypter.shealthsystem.item.BloodItem
                || item instanceof com.scypter.shealthsystem.item.MedicalItem m && m.kind.critical();
    }

    private static void set(AttributeInstance inst, Identifier id, double amount) {
        if (inst == null) return;
        if (amount == 0) inst.removeModifier(id);
        else inst.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static int dec(int v) { return v > 0 ? v - 1 : 0; }
    private static float clamp100(float v) { return Math.max(0f, Math.min(100f, v)); }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) return;
        HealthData d = ModAttachments.get(player);
        d.legStamina = clamp100(d.legStamina - 6f);
        if (d.blood < 45f && player.getRandom().nextFloat() < (45f - d.blood) / 90f) faint(player, d);
        for (int i = 0; i < HealthData.N; i++)
            if (d.freshWound[i] > 0 && player.getRandom().nextFloat() < 0.15f) { d.heavyBleed[i] = true; d.freshWound[i] = 0; }
        d.dirty = true;
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) return;
        HealthData d = ModAttachments.get(player);
        ItemStack held = player.getMainHandItem();
        float cost = held.is(net.minecraft.tags.ItemTags.AXES) || held.is(Items.MACE) ? 8f : held.has(DataComponents.WEAPON) ? 5f : 2f;
        d.armStamina = clamp100(d.armStamina - cost);
        d.dirty = true;
    }

    @SubscribeEvent
    public static void onUseStart(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof Player player)) return;
        var anim = event.getItem().getUseAnimation();
        if (anim != ItemUseAnimation.EAT && anim != ItemUseAnimation.DRINK) return;
        HealthData d = ModAttachments.get(player);
        if (d.painSuppressed()) return;
        BodyPart arm = armFor(player, player.getUsedItemHand());
        if (d.armImpaired(arm)) event.setDuration((int) (event.getDuration() * 1.7f));
    }

    @SubscribeEvent
    public static void onUseFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        HealthData d = ModAttachments.get(player);
        ItemStack s = event.getItem();
        var rnd = player.getRandom();
        if (Afflictions.isSpoiled(player.level(), s)) {
            d.poisonTicks = Math.max(d.poisonTicks, 20 * 75);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.shealthsystem.food_poisoning").withStyle(net.minecraft.ChatFormatting.DARK_GREEN), true);
        }
        if (s.is(Items.POTION)) {
            PotionContents pc = s.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
            if (pc.is(Potions.WATER)) {
                d.hydration = Math.min(100f, d.hydration + 35f);
                d.dryMouthTicks = 0;
                if (rnd.nextFloat() < 0.35f) {
                    d.parasiteTicks = 1;
                    player.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.shealthsystem.parasites").withStyle(net.minecraft.ChatFormatting.DARK_GREEN), true);
                }
            } else d.hydration = Math.min(100f, d.hydration + 15f);
        } else if (s.is(Items.MILK_BUCKET)) d.hydration = Math.min(100f, d.hydration + 25f);
        else if (s.is(Items.HONEY_BOTTLE)) { d.hydration = Math.min(100f, d.hydration + 10f); d.stress = Math.max(0, d.stress - 30f); }
        else if (s.is(Items.MELON_SLICE) || s.is(Items.SWEET_BERRIES) || s.is(Items.GLOW_BERRIES) || s.is(Items.APPLE)) d.hydration = Math.min(100f, d.hydration + 6f);
        else if (s.is(Items.MUSHROOM_STEW) || s.is(Items.BEETROOT_SOUP) || s.is(Items.RABBIT_STEW) || s.is(Items.SUSPICIOUS_STEW)) d.hydration = Math.min(100f, d.hydration + 12f);
        else if (s.is(Items.BREAD) || s.is(Items.COOKIE) || s.is(Items.DRIED_KELP) || s.is(Items.BAKED_POTATO)) {
            d.dryMouthTicks = 20 * 90;
            d.hydration = Math.max(0, d.hydration - 4f);
        }

        float worm = s.is(Items.ROTTEN_FLESH) ? 0.5f : s.is(Items.CHICKEN) ? 0.35f
                : s.is(Items.BEEF) || s.is(Items.PORKCHOP) || s.is(Items.MUTTON) || s.is(Items.RABBIT) || s.is(Items.COD) || s.is(Items.SALMON) ? 0.2f : 0f;
        if (worm > 0 && d.parasiteTicks <= 0 && rnd.nextFloat() < worm * (Environment.isUnsanitary(player) ? 1.5f : 1f)) {
            d.parasiteTicks = 1;
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.shealthsystem.parasites").withStyle(net.minecraft.ChatFormatting.DARK_GREEN), true);
        }

        var foodC = s.get(DataComponents.FOOD);
        if (d.parasiteTicks > 0 && foodC != null) {
            var fd = player.getFoodData();
            fd.setFoodLevel(Math.max(0, fd.getFoodLevel() - Math.round(foodC.nutrition() * 0.4f)));
            fd.setSaturation(Math.max(0f, fd.getSaturationLevel() - foodC.saturation() * 0.4f));
        }
        if (s.is(Items.COOKIE) || s.is(Items.PUMPKIN_PIE) || s.is(Items.CAKE) || s.is(Items.GOLDEN_APPLE)) d.stress = Math.max(0, d.stress - 12f);
        d.dirty = true;
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        HealthData n = ModAttachments.get(event.getEntity()), o = ModAttachments.get(event.getOriginal());
        n.bloodType = o.bloodType;
        n.bloodKnown = o.bloodKnown;
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            HealthData d = ModAttachments.get(p);
            if (!event.isEndConquered()) d.reset();
            p.setHealth(p.getMaxHealth());
            p.syncData(ModAttachments.HEALTH);
        }
    }

    private SurvivalHandler() {}
}
