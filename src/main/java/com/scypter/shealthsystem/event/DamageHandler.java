package com.scypter.shealthsystem.event;

import com.scypter.shealthsystem.Config;
import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.body.WeightZone;
import com.scypter.shealthsystem.network.ScreenFxPayload;
import com.scypter.shealthsystem.registry.ModAttachments;
import com.scypter.shealthsystem.registry.ModDamageTypes;
import com.scypter.shealthsystem.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = SHealthSystem.MODID)
public final class DamageHandler {

    public static final float DAMAGE_SCALE = 5f;
    public static final float HEAL_SCALE = 1f;

    private static boolean isOwnLethal(DamageSource src) {
        return src.is(ModDamageTypes.FATAL_WOUND) || src.is(ModDamageTypes.LIMB_FAILURE)
                || src.is(ModDamageTypes.BLOOD_LOSS) || src.is(ModDamageTypes.ZOMBIE_VIRUS);
    }

    @SubscribeEvent
    public static void onIncoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer) || isOwnLethal(event.getSource())) return;

        event.getContainer().addModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> 0f);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDamagePre(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        DamageSource src = event.getSource();
        if (isOwnLethal(src)) return;
        HealthData d = ModAttachments.get(player);
        float raw = event.getNewDamage();
        boolean invulnerable = player.isCreative() || player.isSpectator();
        if (invulnerable && src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (raw <= 0 || invulnerable) {
            event.setNewDamage(0);
            return;
        }
        if (src.is(DamageTypes.STARVE)) {
            event.setNewDamage(0);
            return;
        }

        float amount = raw * DAMAGE_SCALE * Config.damage();
        boolean dead;
        boolean explosion = src.is(DamageTypeTags.IS_EXPLOSION);
        BodyPart part = null;

        if (src.is(DamageTypeTags.IS_FALL)) {
            float legsArmor = armorFor(player, BodyPart.LEFT_LEG)[0];
            amount = reduceByArmor(player, src, amount, legsArmor * 0.5f, 0);
            dead = d.damage(BodyPart.LEFT_LEG, amount / 2f) | d.damage(BodyPart.RIGHT_LEG, amount / 2f);
        } else if (explosion || isWholeBody(src)) {
            if (explosion) {
                float avgArmor = (armorFor(player, BodyPart.THORAX)[0] + armorFor(player, BodyPart.HEAD)[0] + armorFor(player, BodyPart.LEFT_LEG)[0]) / 3f;
                amount = reduceByArmor(player, src, amount, avgArmor, 0);
            }
            dead = d.disperse(amount);
        } else if (src.is(DamageTypes.DROWN)) {
            part = BodyPart.THORAX;
            dead = d.damage(part, amount);
        } else {
            part = Hardcore.biasPart(src.getEntity(), src.getDirectEntity(), pickPart(player, src), player.getRandom());
            float[] armor = armorFor(player, part);
            float before = amount;
            Trauma trauma = Trauma.of(src);
            EquipmentSlot cover = coverSlot(part);
            boolean weak = cover == null || Trauma.weakArmor(player, cover);
            float armorMul = switch (trauma) {
                case SLASHING -> weak ? 1f : 1.3f;
                case PIERCING -> weak ? 0.4f : 0.85f;
                default -> 1f;
            };
            if (!src.is(DamageTypeTags.BYPASSES_ARMOR)) amount = reduceByArmor(player, src, amount, armor[0] * armorMul, armor[1]);

            if (trauma == Trauma.BLUNT && armor[0] > 0) amount += (before - amount) * 0.35f;
            dead = d.damage(part, amount);
            lastTrauma = trauma;
            lastArmored = armor[0] > 0;

            float cond = armorCondition(player, part);
            if (armor[0] > 0 && cond < 0.5f && before - amount >= 3f && player.getRandom().nextFloat() < (0.5f - cond) * 1.2f) {
                d.lightBleed[part.ordinal()] = true;
                dead |= d.damage(part.isLimb() ? part : BodyPart.STOMACH, (before - amount) * 0.3f);
                player.displayClientMessage(Component.translatable("msg.shealthsystem.blunt_trauma").withStyle(ChatFormatting.GOLD), true);
            }

            if (src.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow && !(src.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.ThrownTrident)
                    && !d.blacked(part) && d.arrows[part.ordinal()] < 3 && player.getRandom().nextFloat() < (lastArmored && !weak ? 0.3f : 0.6f)) {
                d.arrows[part.ordinal()]++;
                player.displayClientMessage(Component.translatable("msg.shealthsystem.arrow_stuck", Component.translatable("part.shealthsystem." + part.id)).withStyle(ChatFormatting.RED), true);
            }

            if (part == BodyPart.HEAD && armor[0] > 0 && before - amount >= 6f) {
                d.tinnitusTicks = Math.max(d.tinnitusTicks, 120 + player.getRandom().nextInt(80));
                player.level().playSound(null, player.blockPosition(), ModSounds.HELMET_RICOCHET.get(), SoundSource.PLAYERS, 1f, 1f);
            }
        }

        if (part == null) { lastTrauma = Trauma.of(src); lastArmored = false; }
        d.lastHit = amount;
        applySideEffects(player, d, src, part, amount, explosion);

        if (amount >= 8f) {
            if (d.criticalTreatment()) SurvivalHandler.fumble(player, d);
            if (SurvivalHandler.criticalUse(player)) {
                player.stopUsingItem();
                player.level().playSound(null, player.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 0.8f, 0.7f);
                player.displayClientMessage(Component.translatable("msg.shealthsystem.fumbled").withStyle(ChatFormatting.GOLD), true);
            }
        }
        d.stress = Math.min(100f, d.stress + 4f);
        d.dirty = true;

        if (dead || d.vitalDead()) {
            d.pendingDeath = true;
            event.setNewDamage(0);
            return;
        }
        float target = targetHealth(player, d);
        event.setNewDamage(Math.max(0f, player.getHealth() - target));
    }

    private static boolean isWholeBody(DamageSource src) {
        return src.is(DamageTypeTags.IS_FIRE) || src.is(DamageTypes.MAGIC) || src.is(DamageTypes.INDIRECT_MAGIC)
                || src.is(DamageTypes.WITHER) || src.is(DamageTypeTags.IS_FREEZING) || src.is(DamageTypes.IN_WALL)
                || src.is(DamageTypes.CRAMMING) || src.is(DamageTypes.FELL_OUT_OF_WORLD) || src.is(DamageTypeTags.IS_LIGHTNING)
                || src.is(DamageTypes.SONIC_BOOM) || src.is(DamageTypes.DRAGON_BREATH) || src.is(DamageTypes.GENERIC_KILL)
                || src.is(DamageTypes.GENERIC);
    }

    private static void applySideEffects(ServerPlayer player, HealthData d, DamageSource src, BodyPart part, float amount, boolean explosion) {
        var rnd = player.getRandom();
        Trauma trauma = lastTrauma;
        boolean cutting = trauma != Trauma.OTHER || src.getEntity() != null || src.getDirectEntity() instanceof Projectile;

        if (part != null && cutting) {
            int i = part.ordinal();
            boolean alive = !d.blacked(part);
            switch (trauma) {
                case SLASHING -> {
                    float k = lastArmored ? 0.6f : (part == BodyPart.LEFT_ARM || part == BodyPart.RIGHT_ARM ? 1.3f : 1f);
                    if (alive && rnd.nextFloat() < Math.min(0.35f, amount / 50f) * k) d.heavyBleed[i] = true;
                    else if (rnd.nextFloat() < Math.min(0.75f, amount / 20f) * k) d.lightBleed[i] = true;
                    if (part.isLimb() && amount >= 25f && rnd.nextFloat() < 0.03f * Config.fracture() * d.fractureRisk(part)) fracture(player, d, part);
                }
                case BLUNT -> {
                    if (rnd.nextFloat() < Math.min(0.3f, amount / 40f) * (lastArmored ? 0.2f : 1f)) d.lightBleed[i] = true;
                    if (part.isLimb() && amount >= 15f && rnd.nextFloat() < Math.min(0.45f, amount / 70f) * Config.fracture() * d.fractureRisk(part)) fracture(player, d, part);
                    if (part == BodyPart.HEAD && amount >= 6f) d.concussionTicks = Math.max(d.concussionTicks, 160);
                    if (amount >= 25f && d.shockTicks <= 0) d.shockTicks = 160;
                }
                case PIERCING -> {
                    if (alive && rnd.nextFloat() < Math.min(0.4f, amount / 40f)) d.heavyBleed[i] = true;
                    else if (rnd.nextFloat() < 0.6f) d.lightBleed[i] = true;
                }
                default -> {
                    if (alive && rnd.nextFloat() < Math.min(0.30f, amount / 60f)) d.heavyBleed[i] = true;
                    else if (rnd.nextFloat() < Math.min(0.6f, amount / 25f)) d.lightBleed[i] = true;
                    if (part.isLimb() && amount >= 25f && rnd.nextFloat() < 0.15f * Config.fracture() * d.fractureRisk(part)) fracture(player, d, part);
                }
            }
            if (src.getEntity() instanceof Zombie z && !(z instanceof net.minecraft.world.entity.monster.zombie.ZombifiedPiglin)
                    && d.zombieStage == 0 && rnd.nextFloat() < 0.12f * Config.infection()) {
                d.zombieStage = 1;
                d.zombieTicks = 20 * 60 * (5 + rnd.nextInt(6));
            }
            float infChance = src.getEntity() instanceof Zombie ? 1f : Environment.isUnsanitary(player) ? 0.35f : 0f;
            if (d.badAir) infChance = Math.min(1f, Math.max(infChance, 0.12f) * 3f);
            if ((d.lightBleed[i] || d.heavyBleed[i]) && rnd.nextFloat() < infChance * Config.infection()) {
                if (!d.infected && d.pendingInfectionTicks <= 0) {
                    d.pendingInfectionTicks = 20 * 60;
                    player.displayClientMessage(Component.translatable("msg.shealthsystem.dirty_wound").withStyle(ChatFormatting.GOLD), true);
                }
            }
        }

        if (explosion) {
            d.tinnitusTicks = Math.max(d.tinnitusTicks, 100 + rnd.nextInt(100));
            d.concussionTicks = Math.max(d.concussionTicks, 160);
            for (BodyPart p : BodyPart.VALUES) {
                if (p.isLimb() && rnd.nextFloat() < Math.min(0.35f, amount / 120f) * Config.fracture() * d.fractureRisk(p)) fracture(player, d, p);
                if (rnd.nextFloat() < 0.25f) d.lightBleed[p.ordinal()] = true;
            }
        }

        if (part == BodyPart.HEAD && amount >= 8f) {
            d.concussionTicks = Math.max(d.concussionTicks, 200);
            PacketDistributor.sendToPlayer(player, new ScreenFxPayload(ScreenFxPayload.HEADSHOT_BLINK, 8));
            if (rnd.nextFloat() < 0.2f) dropHeld(player);
        }
        if (explosion && rnd.nextFloat() < 0.2f) dropHeld(player);

        boolean newlyBlacked = part != null && d.blacked(part);
        if ((amount >= 35f || newlyBlacked) && d.shockTicks <= 0) {
            d.shockTicks = 200;
            d.postShockTicks = 0;
        }
    }

    public static void fracture(Player player, HealthData d, BodyPart p) {
        if (!p.isLimb() || d.fracture[p.ordinal()]) return;
        d.fracture[p.ordinal()] = true;
        d.dirty = true;
        player.level().playSound(null, player.blockPosition(), ModSounds.BONE_BREAK.get(), SoundSource.PLAYERS, 1.2f, 1f);
        player.displayClientMessage(Component.translatable("msg.shealthsystem.fracture", Component.translatable("part.shealthsystem." + p.id)).withStyle(ChatFormatting.RED), true);
    }

    private static void dropHeld(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) return;
        player.drop(held.copy(), true);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    public static BodyPart pickPart(Player player, DamageSource src) {
        var rnd = player.getRandom();
        Entity direct = src.getDirectEntity();
        Entity attacker = src.getEntity();
        Vec3 hit = null;
        if (direct instanceof Projectile) hit = direct.position();
        else if (attacker != null) hit = attacker.getEyePosition().add(0, -0.25, 0);
        else if (src.getSourcePosition() != null) hit = src.getSourcePosition();
        if (hit == null) return BodyPart.VALUES[rnd.nextInt(BodyPart.VALUES.length)];

        double h = (hit.y - player.getY()) / player.getBbHeight();

        if (!(direct instanceof Projectile)) h += rnd.nextGaussian() * 0.22;
        h = Mth.clamp(h, 0, 1);

        Vec3 look = player.getViewVector(1f).multiply(1, 0, 1).normalize();
        Vec3 to = hit.subtract(player.position()).multiply(1, 0, 1);
        boolean right = look.x * to.z - look.z * to.x > 0;
        if (rnd.nextFloat() < 0.25f) right = !right;

        if (h > 0.82) return BodyPart.HEAD;
        if (h > 0.45) {
            if (rnd.nextFloat() < 0.33f) return right ? BodyPart.RIGHT_ARM : BodyPart.LEFT_ARM;
            return h > 0.62 ? BodyPart.THORAX : BodyPart.STOMACH;
        }
        return right ? BodyPart.RIGHT_LEG : BodyPart.LEFT_LEG;
    }

    public static float[] armorFor(Player p, BodyPart part) {
        return switch (part) {
            case HEAD -> scaled(p, EquipmentSlot.HEAD, 4.5f);
            case THORAX -> scaled(p, EquipmentSlot.CHEST, 2.5f);
            case STOMACH -> add(scaled(p, EquipmentSlot.CHEST, 2.2f), scaled(p, EquipmentSlot.LEGS, 1.0f));
            case LEFT_LEG, RIGHT_LEG -> add(scaled(p, EquipmentSlot.LEGS, 3.0f), scaled(p, EquipmentSlot.FEET, 1.5f));
            case LEFT_ARM, RIGHT_ARM -> new float[]{0, 0};
        };
    }

    private static Trauma lastTrauma = Trauma.OTHER;
    private static boolean lastArmored;

    private static EquipmentSlot coverSlot(BodyPart part) {
        return switch (part) {
            case HEAD -> EquipmentSlot.HEAD;
            case THORAX, STOMACH -> EquipmentSlot.CHEST;
            case LEFT_LEG, RIGHT_LEG -> EquipmentSlot.LEGS;
            default -> null;
        };
    }

    public static float armorCondition(Player p, BodyPart part) {
        return switch (part) {
            case HEAD -> cond(p, EquipmentSlot.HEAD);
            case THORAX -> cond(p, EquipmentSlot.CHEST);
            case STOMACH -> Math.min(cond(p, EquipmentSlot.CHEST), cond(p, EquipmentSlot.LEGS));
            case LEFT_LEG, RIGHT_LEG -> cond(p, EquipmentSlot.LEGS);
            default -> 1f;
        };
    }

    private static float cond(Player p, EquipmentSlot slot) {
        ItemStack s = p.getItemBySlot(slot);
        if (s.isEmpty() || !s.isDamageableItem() || s.getMaxDamage() <= 0) return 1f;
        return 1f - s.getDamageValue() / (float) s.getMaxDamage();
    }

    private static float[] add(float[] a, float[] b) { return new float[]{a[0] + b[0], a[1] + b[1]}; }

    private static float[] scaled(Player p, EquipmentSlot slot, float mul) {
        ItemStack s = p.getItemBySlot(slot);
        if (s.isEmpty()) return new float[]{0, 0};
        float armor = 0, tough = 0;
        ItemAttributeModifiers mods = s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        for (var e : mods.modifiers()) {
            if (e.attribute().equals(Attributes.ARMOR)) armor += (float) e.modifier().amount();
            else if (e.attribute().equals(Attributes.ARMOR_TOUGHNESS)) tough += (float) e.modifier().amount();
        }

        float c = cond(p, slot);
        float eff = c >= 0.5f ? 1f : (float) Math.pow(c / 0.5f, 2.2);
        return new float[]{Math.min(30f, armor * mul * eff), tough * eff};
    }

    private static float reduceByArmor(Player p, DamageSource src, float amount, float armor, float toughness) {
        if (armor <= 0) return amount;

        return CombatRules.getDamageAfterAbsorb(p, amount / DAMAGE_SCALE, src, armor, toughness) * DAMAGE_SCALE;
    }

    public static float targetHealth(Player p, HealthData d) {
        float ratio = d.totalHp() / d.totalMax();
        return Math.max(0.5f, p.getMaxHealth() * ratio);
    }

    public static void syncVanillaHealth(Player p, HealthData d) {
        if (p.isDeadOrDying()) return;
        p.setHealth(targetHealth(p, d));
    }

    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        HealthData d = ModAttachments.get(player);
        event.setCanceled(true);
        if (d.infected || d.anyArrow()) return;

        long now = player.level().getGameTime();
        if (now - d.lastHealTime < 60) return;
        d.lastHealTime = now;
        d.heal(Math.min(1.5f, event.getAmount() * HEAL_SCALE) * (d.anyBurn() ? 0.5f : 1f));
        syncVanillaHealth(player, d);
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) return;
        HealthData d = ModAttachments.get(player);
        double dist = event.getDistance();
        var rnd = player.getRandom();
        float cushion = Math.min(1f, event.getDamageMultiplier());
        boolean boots = !player.getItemBySlot(EquipmentSlot.FEET).isEmpty();
        if (boots) event.setDamageMultiplier(event.getDamageMultiplier() * 0.8f);

        if (dist >= 1.0 && d.impairedLegs() > 0) {
            player.level().playSound(null, player.blockPosition(), ModSounds.PAIN.get(), SoundSource.PLAYERS, 0.8f, 1f);
        }
        WeightZone zone = d.weightZone();
        float chance = 0f;
        if (dist >= 4.0) chance = (float) (dist - 3.0) * 0.12f;
        if (zone == WeightZone.YELLOW && dist >= 2.0) chance += 0.15f + (float) (dist - 2.0) * 0.08f;
        if (zone == WeightZone.RED && dist >= 2.0) chance = 1f;
        if (boots && zone != WeightZone.RED) chance *= 0.6f;
        BodyPart leg = rnd.nextBoolean() ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG;
        chance *= cushion * Config.fracture() * d.fractureRisk(leg);
        if (chance > 0 && rnd.nextFloat() < chance) {
            fracture(player, d, leg);
            if (dist >= 8 && rnd.nextFloat() < 0.4f) fracture(player, d, rnd.nextBoolean() ? BodyPart.LEFT_ARM : BodyPart.RIGHT_ARM);
        }
    }

    private DamageHandler() {}
}
