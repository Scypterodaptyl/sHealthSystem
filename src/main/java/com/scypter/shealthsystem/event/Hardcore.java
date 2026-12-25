package com.scypter.shealthsystem.event;

import com.scypter.shealthsystem.Config;
import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.body.BloodType;
import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.item.MedicalItem;
import com.scypter.shealthsystem.item.Transfusion;
import com.scypter.shealthsystem.registry.ModAttachments;
import com.scypter.shealthsystem.registry.ModComponents;
import com.scypter.shealthsystem.registry.ModItems;
import com.scypter.shealthsystem.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = SHealthSystem.MODID)
public final class Hardcore {

    public static boolean tryComa(ServerPlayer p, HealthData d) {
        if (!Config.coma() || d.inComa() || d.comaUsed || d.lastHit >= 40f || d.blacked(BodyPart.HEAD) || d.deathCause == 1) return false;
        if (!d.blacked(BodyPart.THORAX) && d.deathCause != 2) return false;
        d.comaTicks = 900 + p.getRandom().nextInt(300);
        d.comaAdrenaline = false;
        d.hp[BodyPart.THORAX.ordinal()] = Math.max(1f, d.hp[BodyPart.THORAX.ordinal()]);
        d.blood = Math.max(4f, d.blood);
        d.deathCause = 0;
        d.dirty = true;
        p.stopUsingItem();
        com.scypter.shealthsystem.network.TreatPayload.cancel(d);
        p.level().playSound(null, p.blockPosition(), ModSounds.GROAN.get(), SoundSource.PLAYERS, 1.5f, 0.8f);
        p.displayClientMessage(Component.translatable("msg.shealthsystem.coma").withStyle(ChatFormatting.DARK_RED), false);
        for (ServerPlayer o : p.level().players())
            if (o != p && o.distanceToSqr(p) < 64 * 64)
                o.displayClientMessage(Component.translatable("msg.shealthsystem.coma_other", p.getName()).withStyle(ChatFormatting.RED), true);
        return true;
    }

    public static boolean tickComa(ServerPlayer p, HealthData d) {
        if (!d.inComa()) return false;
        d.comaTicks--;
        if (d.anyBleeding()) d.blood -= 0.015f * Config.bleeding();
        p.setForcedPose(Pose.SWIMMING);
        p.setSprinting(false);
        if (p.tickCount % 20 == 0) {
            p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 9, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
            d.dirty = true;
        }
        if (p.tickCount % 70 == 0) p.level().playSound(null, p.blockPosition(), ModSounds.BREATH.get(), SoundSource.PLAYERS, 0.35f, 0.7f);
        if (d.comaTicks <= 0 && d.blood >= 30f && !d.anyBleeding() && p.getRandom().nextFloat() < Config.comaWakeChance()) {
            revive(p, null, d);
            Advancements.grant(p, "survivor");
            return true;
        }
        if (d.comaTicks <= 0 || d.blood <= 0f) {
            if (d.blood <= 0f) d.deathCause = 2;
            die(d);
        }
        return true;
    }

    private static void die(HealthData d) {
        d.comaTicks = 0;
        d.hp[BodyPart.THORAX.ordinal()] = 0f;
        d.comaUsed = true;
        d.pendingDeath = true;
    }

    public static void giveUp(ServerPlayer p) {
        HealthData d = ModAttachments.get(p);
        if (p.isAlive() && d.inComa()) die(d);
    }

    private static void revive(ServerPlayer target, ServerPlayer medic, HealthData d) {
        d.comaTicks = 0;
        d.comaAdrenaline = false;
        int t = BodyPart.THORAX.ordinal();
        if (Config.scars() && d.scar[t] < HealthData.MAX_SCARS) {
            d.maxHp[t] *= 0.9f;
            d.addScar(t);
            target.displayClientMessage(Component.translatable("msg.shealthsystem.scar", Component.translatable("part.shealthsystem.thorax")).withStyle(ChatFormatting.GRAY), false);
        }
        d.hp[t] = Math.max(d.hp[t], d.maxHp[t] * 0.2f);
        d.shockTicks = 200;
        d.concussionTicks = Math.max(d.concussionTicks, 300);
        d.stress = 85f;
        d.dirty = true;
        target.setForcedPose(null);
        target.removeEffect(MobEffects.BLINDNESS);
        DamageHandler.syncVanillaHealth(target, d);
        target.level().playSound(null, target.blockPosition(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 1.2f, 0.8f);
        target.displayClientMessage(Component.translatable("msg.shealthsystem.revived").withStyle(ChatFormatting.GREEN), false);
        if (medic != null) Advancements.grant(medic, "rescue");
        if (medic != null) medic.displayClientMessage(Component.translatable("msg.shealthsystem.revived_other", target.getName()).withStyle(ChatFormatting.GREEN), true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Player tp) || !ModAttachments.get(tp).inComa()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer medic) || !(tp instanceof ServerPlayer target) || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (ModAttachments.get(medic).inComa()) return;
        HealthData d = ModAttachments.get(target);
        ModAttachments.get(medic).lastAidTime = medic.level().getGameTime();
        ItemStack held = medic.getMainHandItem();
        if (held.isEmpty()) {
            if (medic.isShiftKeyDown() || ModAttachments.get(medic).dragTarget != null) Aid.toggleDrag(medic, target);
            else Aid.examine(medic, target, false);
            return;
        }
        if (held.is(ModItems.STETHOSCOPE.get())) { Aid.examine(medic, target, true); return; }
        ServerLevel level = medic.level();
        boolean used = false;
        if (held.getItem() instanceof MedicalItem med) {
            switch (med.kind) {
                case ADRENALINE -> {
                    d.comaAdrenaline = true;
                    MedicalItem.dose(d, 6f);
                    level.playSound(null, target.blockPosition(), ModSounds.INJECTOR.get(), SoundSource.PLAYERS, 1f, 1f);
                    medic.displayClientMessage(Component.translatable("msg.shealthsystem.coma_adrenaline").withStyle(ChatFormatting.YELLOW), true);
                    used = true;
                }
                case IV_BAG -> { Transfusion.transfuse(target, BloodType.O_NEG, 45f, false, medic); used = true; }
                case SALINE -> { d.blood = Math.min(100f, d.blood + 20f); used = true; }
                case BANDAGE, TOURNIQUET -> {
                    for (int i = 0; i < HealthData.N; i++) {
                        if (med.kind == MedicalItem.Kind.TOURNIQUET && d.heavyBleed[i]) { d.heavyBleed[i] = false; used = true; break; }
                        if (med.kind == MedicalItem.Kind.BANDAGE && d.lightBleed[i]) { d.lightBleed[i] = false; if (Config.dirtyBandages()) d.dress(i, true); used = true; break; }
                    }
                    if (used) level.playSound(null, target.blockPosition(), med.loopSoundEvent(), SoundSource.PLAYERS, 1f, 1f);
                }
                default -> {}
            }
        } else if (held.is(ModItems.BLOOD_BAG.get())) {
            ModComponents.Blood b = held.get(ModComponents.BLOOD.get());
            if (b != null) { Transfusion.transfuse(target, b.type(), 30f, b.contaminated(), medic); used = true; }
        } else if (held.is(ModItems.DEFIBRILLATOR.get())) {
            if (medic.getCooldowns().isOnCooldown(held)) return;
            medic.getCooldowns().addCooldown(held, 80);
            held.hurtAndBreak(1, medic, EquipmentSlot.MAINHAND);
            level.playSound(null, target.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.2f, 1.8f);
            level.playSound(null, target.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.25f, 2f);
            if (d.comaAdrenaline && d.blood >= 30f) revive(target, medic, d);
            else {
                d.comaTicks = Math.max(1, d.comaTicks - 100);
                medic.displayClientMessage(Component.translatable("msg.shealthsystem.defib_fail").withStyle(ChatFormatting.RED), true);
            }
            d.dirty = true;
            return;
        }
        if (used) {
            if (!medic.getAbilities().instabuild) held.shrink(1);
            Advancements.grant(medic, "helper");
            d.dirty = true;
        }
    }

    @SubscribeEvent
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (blockedHands(event.getEntity())) { event.setCanceled(true); return; }

        if (event.getLevel().getGameTime() - ModAttachments.get(event.getEntity()).lastAidTime <= 2) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (blockedHands(event.getEntity())) { event.setCanceled(true); return; }
        containerDelay(event);
    }

    @SubscribeEvent
    public static void onBreakStart(PlayerInteractEvent.LeftClickBlock event) {
        if (blockedHands(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(AttackEntityEvent event) {
        if (blockedHands(event.getEntity())) event.setCanceled(true);
    }

    private static boolean blockedHands(Player p) {
        if (p.isCreative()) return false;
        HealthData d = ModAttachments.get(p);
        if (d.inComa()) return true;
        if (p instanceof ServerPlayer sp && d.armsCrippled() && !p.getMainHandItem().isEmpty() && p.getRandom().nextFloat() < 0.3f) {
            ItemStack held = p.getMainHandItem().copy();
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sp.drop(held, true);
            sp.level().playSound(null, sp.blockPosition(), ModSounds.PAIN.get(), SoundSource.PLAYERS, 1f, 1f);
            sp.displayClientMessage(Component.translatable("msg.shealthsystem.dropped_pain").withStyle(ChatFormatting.RED), true);
            return true;
        }
        return false;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative()) return;
        HealthData d = ModAttachments.get(p);
        if (d.inComa() && event.getNewDamage() >= 1f) {
            die(d);
            event.setNewDamage(0);
        }
    }

    @SubscribeEvent
    public static void onDamagePost(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative()) return;
        HealthData d = ModAttachments.get(p);
        var src = event.getSource();
        var rnd = p.getRandom();
        float amount = Math.max(event.getNewDamage(), event.getOriginalDamage());
        if (src.is(DamageTypeTags.IS_FIRE) && !p.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            boolean floor = p.isInLava() || src.is(net.minecraft.world.damagesource.DamageTypes.HOT_FLOOR);
            if (rnd.nextFloat() < (p.isInLava() ? 0.6f : 0.12f)) {
                BodyPart part = floor ? (rnd.nextBoolean() ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG) : BodyPart.VALUES[rnd.nextInt(BodyPart.VALUES.length)];
                if (!d.burn[part.ordinal()]) {
                    d.burn[part.ordinal()] = true;
                    d.dirty = true;
                    p.displayClientMessage(Component.translatable("msg.shealthsystem.burn", Component.translatable("part.shealthsystem." + part.id)).withStyle(ChatFormatting.GOLD), true);
                }
            }
        }

        boolean blunt = src.is(DamageTypeTags.IS_FALL) || src.is(DamageTypeTags.IS_EXPLOSION) || Trauma.of(src) == Trauma.BLUNT;
        if (blunt && amount >= 5f) shatter(p, amount);

        if (src.getEntity() instanceof Spider && rnd.nextFloat() < 0.2f) {
            p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 6, false, false));
            p.setSprinting(false);
            p.displayClientMessage(Component.translatable("msg.shealthsystem.knocked_down").withStyle(ChatFormatting.GOLD), true);
        }

        if (amount >= 4f) SurvivalHandler.alertMobs(p, 10);
    }

    private static final Set<net.minecraft.world.item.Item> FRAGILE() {
        return Set.of(ModItems.MORPHINE.get(), ModItems.ADRENALINE.get(), ModItems.ANTIVIRAL.get(), ModItems.IV_BAG.get(),
                ModItems.SALINE.get(), ModItems.BLOOD_BAG.get(), ModItems.ANTISEPTIC.get());
    }

    private static void shatter(ServerPlayer p, float amount) {
        var fragile = FRAGILE();
        Inventory inv = p.getInventory();
        float chance = Math.min(0.6f, amount / 25f);
        boolean any = false;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && fragile.contains(s.getItem()) && p.getRandom().nextFloat() < chance) { s.shrink(1); any = true; }
        }
        if (any) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9f, 1.3f);
            p.displayClientMessage(Component.translatable("msg.shealthsystem.ampoules_broke").withStyle(ChatFormatting.GOLD), true);
        }
    }

    @SubscribeEvent
    public static void onShield(LivingShieldBlockEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative() || !event.getBlocked()) return;
        HealthData d = ModAttachments.get(p);
        d.armStamina = Math.max(0f, d.armStamina - event.getBlockedDamage() * 2.5f);
        d.dirty = true;
        if (d.armStamina <= 0f) {
            event.setBlockedDamage(0f);
            InteractionHand hand = p.getUsedItemHand();
            ItemStack shield = p.getItemInHand(hand).copy();
            p.stopUsingItem();
            p.setItemInHand(hand, ItemStack.EMPTY);
            p.drop(shield, true);
            d.concussionTicks = Math.max(d.concussionTicks, 120);
            p.level().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BREAK.value(), SoundSource.PLAYERS, 1f, 0.8f);
        }
    }

    private static final Identifier CRAWL_ID = SHealthSystem.id("crawl");
    private static final Map<UUID, long[]> OPENING = new HashMap<>();
    private static final Map<UUID, BlockPos> OPENING_POS = new HashMap<>();

    @SubscribeEvent
    public static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        OPENING.remove(event.getEntity().getUUID());
        OPENING_POS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        if (p.isCreative() || p.isSpectator()) {
            if (p.getForcedPose() == Pose.SWIMMING) p.setForcedPose(null);
            var sp = p.getAttribute(Attributes.MOVEMENT_SPEED);
            if (sp != null) sp.removeModifier(CRAWL_ID);
            return;
        }
        HealthData d = ModAttachments.get(p);
        if (d.inComa()) return;
        ServerLevel level = p.level();
        long t = p.tickCount;
        var rnd = p.getRandom();

        boolean crawl = d.crawling();
        p.setForcedPose(crawl ? Pose.SWIMMING : null);
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            if (crawl) speed.addOrUpdateTransientModifier(new AttributeModifier(CRAWL_ID, -0.7, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            else speed.removeModifier(CRAWL_ID);
        }
        if (crawl && t % 8 == 0 && p.getKnownMovement().horizontalDistanceSqr() > 0.0001)
            level.sendParticles(new DustParticleOptions(0x7A0A0A, 1.4f), p.getX(), p.getY() + 0.05, p.getZ(), 3, 0.2, 0.0, 0.2, 0);

        int burns = d.burnCount();
        if (burns > 0) {
            d.hydration = Math.max(0f, d.hydration - 0.0005f * burns);
            if (t % 200 == 0) for (BodyPart b : BodyPart.VALUES) if (d.burn[b.ordinal()]) d.damage(b, 0.5f);
            if (t % 20 == 0 && Environment.isUnsanitary(p) && !d.infected && d.pendingInfectionTicks <= 0 && rnd.nextFloat() < 0.004f * burns * Config.infection())
                d.pendingInfectionTicks = 20 * 60;
        }

        d.sinceDose++;
        if (t % 60 == 0) d.lastHit = 0;
        float w = d.withdrawal();
        d.addiction = Math.max(0f, d.addiction - (w > 0 ? 0.003f : 0.0006f));
        if (w > 0) {
            if (t % 40 == 0) d.stress = Math.min(100f, d.stress + 3f * w);
            if (t % 100 == 0) d.disperse(0.6f * HealthData.N * w);
            if (t % 600 == 0) p.displayClientMessage(Component.translatable("msg.shealthsystem.withdrawal").withStyle(ChatFormatting.DARK_PURPLE), true);
        }
        if (t % 20 == 0 && (d.addiction > 0 || w > 0)) d.dirty = true;

        if (t % 20 == 0) tickTemperature(p, d, level);

        if (t % 10 == 0) enforceSlots(p);

        long[] op = OPENING.get(p.getUUID());
        if (op != null) {
            BlockPos pos = OPENING_POS.get(p.getUUID());
            if (pos == null || p.distanceToSqr(Vec3.atCenterOf(pos)) > 25 || p.getKnownMovement().horizontalDistanceSqr() > 0.01) {
                OPENING.remove(p.getUUID());
                OPENING_POS.remove(p.getUUID());
                com.scypter.shealthsystem.network.ModNetwork.fx(p, com.scypter.shealthsystem.network.ScreenFxPayload.SEARCH, 0);
            } else if (level.getGameTime() >= op[0]) {
                OPENING.remove(p.getUUID());
                OPENING_POS.remove(p.getUUID());
                BlockState st = level.getBlockState(pos);
                st.useWithoutItem(level, p, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            }
        }
    }

    private static void tickTemperature(ServerPlayer p, HealthData d, ServerLevel level) {
        BlockPos pos = p.blockPosition();
        boolean rain = level.isRainingAt(p.blockPosition().above());
        boolean heat = nearHeat(level, pos);

        if (p.isInWater()) d.wetness = 100f;
        else if (rain) d.wetness = Math.min(100f, d.wetness + 5f);
        else {
            float dry = 1.6f;
            if (heat) dry += 10f;
            if (Environment.hot(p)) dry += 6f;
            if (p.isSprinting()) dry += 1f;
            d.wetness = Math.max(0f, d.wetness - dry);
        }

        float target;
        if (level.dimension() == Level.NETHER) target = 38.5f;
        else {
            float bt = level.getBiome(pos).value().getBaseTemperature();
            target = 36.6f + (bt - 0.6f) * 1.6f;
            boolean sky = level.canSeeSky(pos);
            if (sky && !level.isBrightOutside()) target -= 0.7f;
            if (!sky && pos.getY() < 40) target -= 0.6f;
            if (rain) target -= 0.5f;
        }
        target -= d.wetness / 100f * 2.2f;
        if (p.isInPowderSnow || p.getTicksFrozen() > 0) target -= 3f;

        float insul = 0;
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack a = p.getItemBySlot(s);
            if (a.isEmpty()) continue;
            insul += a.is(com.scypter.shealthsystem.registry.ModTags.WARM_ARMOR) ? 0.4f : 0.15f;
        }
        target += insul * (1f - d.wetness / 200f);
        if (heat) target += 2.5f;
        if (p.isSprinting()) target += 0.6f;
        target = Math.max(30f, Math.min(39f, target));
        if (target > 36.6f && d.bodyTemp >= 36.6f) target = 36.6f;
        float rate = target < d.bodyTemp ? 0.04f : 0.09f;
        d.bodyTemp += Math.max(-rate, Math.min(rate, target - d.bodyTemp));
        d.dirty = true;

        if (d.shivering()) p.causeFoodExhaustion(0.15f);
        if (d.hypothermia() && p.getRandom().nextFloat() < 0.12f) {
            BodyPart[] ext = {BodyPart.LEFT_ARM, BodyPart.RIGHT_ARM, BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG};
            BodyPart b = ext[p.getRandom().nextInt(4)];
            d.damage(b, 1f);
            if (p.getRandom().nextFloat() < 0.2f)
                p.displayClientMessage(Component.translatable("msg.shealthsystem.frostbite", Component.translatable("part.shealthsystem." + b.id)).withStyle(ChatFormatting.AQUA), true);
        }
        if (d.bodyTemp < 33f && p.tickCount % 100 == 0) d.damage(BodyPart.THORAX, 1f);
    }

    private static boolean nearHeat(ServerLevel level, BlockPos c) {
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-3, -1, -3), c.offset(3, 2, 3))) {
            BlockState s = level.getBlockState(q);
            if (s.is(BlockTags.FIRE) || s.is(Blocks.LAVA) || s.is(Blocks.MAGMA_BLOCK)) return true;
            if (s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT)) return true;
            if (s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                    && s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                    && !(s.getBlock() instanceof net.minecraft.world.level.block.RedstoneTorchBlock)
                    && !(s.getBlock() instanceof net.minecraft.world.level.block.RedStoneOreBlock)) return true;
        }
        return false;
    }

    public static float wetWeight(Player p, HealthData d) {
        if (d.wetness <= 1f) return 0f;
        float clothes = 3f;
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
            clothes += Environment.weightOf(p.getItemBySlot(s));
        return clothes * d.wetness / 100f;
    }

    public static boolean hasItem(Player p, net.minecraft.world.item.Item item) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(item)) return true;
        return false;
    }

    public static int hotbarLimit(Player p) { return !Config.lockSlots() || p.getData(ModAttachments.GEAR).hasRig() ? 9 : 5; }

    public static boolean locked(Player p, int slot) {
        if (!Config.lockSlots() || p.isCreative() || p.isSpectator()) return false;
        if (slot < 9) return slot >= hotbarLimit(p);
        if (slot < 36) return slot >= 18 && !p.getData(ModAttachments.GEAR).hasBackpack();
        return false;
    }

    private static void enforceSlots(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty() || !locked(p, i)) continue;
            inv.setItem(i, ItemStack.EMPTY);
            int free = -1;
            for (int j = 0; j < 36 && free < 0; j++) if (!locked(p, j) && inv.getItem(j).isEmpty()) free = j;
            if (free >= 0) inv.setItem(free, s);
            else {
                p.drop(s, false);
                p.displayClientMessage(Component.translatable("msg.shealthsystem.no_room").withStyle(ChatFormatting.GOLD), true);
            }
        }
    }

    private static void containerDelay(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative() || !Config.containerDelay()) return;
        if (p.isSecondaryUseActive() && !p.getMainHandItem().isEmpty()) return;
        BlockPos pos = event.getPos();
        ServerLevel level = p.level();
        var be = level.getBlockEntity(pos);
        if (!(be instanceof Container) || be instanceof com.scypter.shealthsystem.block.RemainsBlockEntity) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (OPENING.containsKey(p.getUUID())) return;
        HealthData d = ModAttachments.get(p);
        int delay = 15;
        if (!d.painSuppressed() && (d.armImpaired(BodyPart.LEFT_ARM) || d.armImpaired(BodyPart.RIGHT_ARM))) delay += 15;
        if (d.stress > 60f) delay += 8;
        OPENING.put(p.getUUID(), new long[]{level.getGameTime() + delay});
        OPENING_POS.put(p.getUUID(), pos.immutable());
        com.scypter.shealthsystem.network.ModNetwork.fx(p, com.scypter.shealthsystem.network.ScreenFxPayload.SEARCH, delay);
        level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 0.6f, 0.8f);
    }

    @SubscribeEvent
    public static void onDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || keepInv(p)) return;
        var g = p.getData(ModAttachments.GEAR);
        for (int i = 0; i < g.items.size(); i++) {
            ItemStack s = g.items.get(i);
            if (s.isEmpty()) continue;
            var e = new net.minecraft.world.entity.item.ItemEntity(p.level(), p.getX(), p.getY() + 0.5, p.getZ(), s);
            e.setDefaultPickUpDelay();
            event.getDrops().add(e);
            g.items.set(i, ItemStack.EMPTY);
        }
    }

    @SubscribeEvent
    public static void onClone(net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone event) {
        if (!event.isWasDeath() || !(event.getEntity() instanceof ServerPlayer np) || !keepInv(np)) return;
        var from = event.getOriginal().getData(ModAttachments.GEAR);
        var to = np.getData(ModAttachments.GEAR);
        for (int i = 0; i < from.items.size(); i++) to.items.set(i, from.items.get(i).copy());
    }

    static boolean keepInv(ServerPlayer p) {
        return p.level().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY);
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Monster m)) return;
        if (m.getTags().contains(ELITE)) return;
        BlockPos pos = m.blockPosition();
        boolean moon = Threats.fullMoon(level, pos);
        if (level.random.nextFloat() >= (moon ? Threats.FULL_MOON_ELITES : 0.07f)) return;
        if (!moon && (level.getMaxLocalRawBrightness(pos) > 2 || (level.canSeeSky(pos) && pos.getY() > 40))) return;
        m.addTag(ELITE);
        var follow = m.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) follow.setBaseValue(Math.max(follow.getBaseValue(), 48));
        var hp = m.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) { hp.setBaseValue(hp.getBaseValue() * 1.5); m.setHealth(m.getMaxHealth()); }
        var spd = m.getAttribute(Attributes.MOVEMENT_SPEED);
        if (spd != null) spd.setBaseValue(spd.getBaseValue() * 1.12);
        var arm = m.getAttribute(Attributes.ARMOR);
        if (arm != null) arm.setBaseValue(arm.getBaseValue() + 4);
    }

    public static final String ELITE = "shealth_elite";

    public static BodyPart biasPart(net.minecraft.world.entity.Entity attacker, net.minecraft.world.entity.Entity direct, BodyPart part, net.minecraft.util.RandomSource rnd) {
        if (attacker instanceof Zombie && !(direct instanceof net.minecraft.world.entity.projectile.Projectile) && rnd.nextFloat() < 0.45f) {

            float r = rnd.nextFloat();
            return r < 0.35f ? BodyPart.LEFT_ARM : r < 0.7f ? BodyPart.RIGHT_ARM : BodyPart.THORAX;
        }
        if (attacker instanceof net.minecraft.world.entity.monster.skeleton.AbstractSkeleton && rnd.nextFloat() < 0.35f) {
            float r = rnd.nextFloat();
            return r < 0.3f ? BodyPart.HEAD : r < 0.65f ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG;
        }
        if (attacker instanceof Spider && rnd.nextFloat() < 0.5f) return rnd.nextBoolean() ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG;
        return part;
    }

    private Hardcore() {}
}
