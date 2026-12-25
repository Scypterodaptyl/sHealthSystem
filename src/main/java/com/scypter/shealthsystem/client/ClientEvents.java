package com.scypter.shealthsystem.client;

import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.body.WeightZone;
import com.scypter.shealthsystem.event.SurvivalHandler;
import com.scypter.shealthsystem.registry.ModAttachments;
import com.scypter.shealthsystem.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

@EventBusSubscriber(modid = SHealthSystem.MODID, value = Dist.CLIENT)
public final class ClientEvents {
    private static Vec3 prevVel = Vec3.ZERO;
    private static boolean playingOwn;

    @SubscribeEvent
    public static void registerKeys(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event) {
        event.registerCategory(ModKeys.CATEGORY);
        event.register(ModKeys.OPEN_HEALTH);
        event.register(ModKeys.SHOW_STATUS);
        event.register(ModKeys.GIVE_UP);
    }

    @SubscribeEvent
    public static void registerExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        for (var item : com.scypter.shealthsystem.registry.ModItems.ALL) event.registerItem(MedHandAnimations.INSTANCE, item.get());
    }

    @SubscribeEvent
    public static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerBelowAll(SHealthSystem.id("screen_fx"), ScreenOverlay::render);
        event.registerAboveAll(SHealthSystem.id("body_hud"), HealthHud::render);
    }

    private static HealthData data() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p == null ? null : p.getData(ModAttachments.HEALTH);
    }

    static float swayAmplitude(LocalPlayer p, HealthData d) {
        float amp = 0;
        boolean aiming = p.isUsingItem() && switch (p.getUseItem().getUseAnimation()) {
            case BOW, CROSSBOW, TRIDENT, SPEAR, SPYGLASS -> true;
            default -> false;
        } || p.getMainHandItem().is(Items.CROSSBOW);
        BodyPart main = SurvivalHandler.armFor(p, InteractionHand.MAIN_HAND);
        BodyPart off = SurvivalHandler.armFor(p, InteractionHand.OFF_HAND);
        float limb = 0;
        if (d.armImpaired(main)) limb += aiming ? 1.6f : 0.3f;
        if (d.armImpaired(off)) limb += aiming ? 0.8f : 0.15f;
        if (d.fracture[main.ordinal()] || d.fracture[off.ordinal()]) limb += aiming ? 1.5f : 0.3f;
        if (d.painSuppressed()) limb *= 0.25f;
        amp += limb;
        if (aiming && d.armStamina <= 0f) amp += 2.5f;
        else if (aiming && d.armStamina < 30f) amp += 0.6f;
        if (d.stress > 40f) amp += (d.stress - 40f) / 60f * (aiming ? 0.8f : 0.3f);
        if (d.concussionTicks > 0) amp += 0.6f;
        amp += d.fatigue() * (aiming ? 1.0f : 0.35f) * (com.scypter.shealthsystem.Config.hardNights() ? 2.2f : 1f);
        if (d.zombieStage >= 3) amp += aiming ? 2.0f : 0.8f;
        if (d.overdosed()) amp += aiming ? 1.8f : 0.7f;
        if (d.shivering()) amp += d.hypothermia() ? (aiming ? 2.2f : 1.0f) : (aiming ? 1.0f : 0.4f);
        amp += d.withdrawal() * (aiming ? 2.4f : 0.9f);
        return amp;
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer p = Minecraft.getInstance().player;
        HealthData d = data();
        if (p == null || d == null || p.isCreative() || p.isSpectator()) return;
        float t = (float) ((p.tickCount + event.getPartialTick()) / 20.0);
        float amp = swayAmplitude(p, d);
        float yaw = (Mth.sin(t * 1.7f) + 0.5f * Mth.sin(t * 4.3f)) * amp * 0.6f;
        float pitch = (Mth.cos(t * 1.3f) + 0.4f * Mth.sin(t * 5.1f)) * amp * 0.45f;
        float roll = 0;
        if (d.shockTicks > 0) roll += Mth.sin(t * 1.1f) * 2.5f;
        if (d.concussionTicks > 0) roll += Mth.sin(t * 2.3f) * 1.2f;
        if (d.legsExhausted) pitch += Mth.sin(t * 6f) * 0.4f;

        float limp = 0; int side = 0;
        for (BodyPart leg : new BodyPart[]{BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG}) {
            float l = d.legImpaired(leg) ? 1f : d.frac(leg) < 0.5f ? 0.45f : 0f;
            if (l > limp) { limp = l; side = leg == BodyPart.LEFT_LEG ? 1 : -1; }
        }
        if (limp > 0 && !d.crawling()) {
            if (d.painSuppressed()) limp *= 0.5f;
            var av = p.avatarState();
            float w = av.getBackwardsInterpolatedWalkDistance((float) event.getPartialTick());
            float bob = Mth.clamp(av.getInterpolatedBob((float) event.getPartialTick()) * 10f, 0f, 1f);
            float step = Mth.sin(w * (float) Math.PI) * side;
            float dip = step > 0 ? step * step : 0;
            pitch += dip * 3.2f * limp * bob;
            roll += dip * 2.6f * limp * bob * side;
        }
        if (ClientFx.coughTicks > 0) {
            float c = ClientFx.coughTicks / 18f;
            pitch += Mth.sin(t * 40f) * 2.2f * c;
            yaw += Mth.cos(t * 33f) * 0.8f * c;
        }
        event.setYaw(event.getYaw() + yaw);
        event.setPitch(event.getPitch() + pitch);
        event.setRoll(event.getRoll() + roll);
    }

    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        var p = event.getPlayer();
        var helmet = p.getItemBySlot(EquipmentSlot.HEAD);
        float mod = 1f;
        if (helmet.is(Items.NETHERITE_HELMET)) mod = 0.93f;
        else if (helmet.is(Items.DIAMOND_HELMET) || helmet.is(Items.IRON_HELMET)) mod = 0.97f;
        HealthData d = p.getData(ModAttachments.HEALTH);
        if (d.hydration < 25f) mod *= 0.95f;
        event.setNewFovModifier(event.getNewFovModifier() * mod);
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        if (playingOwn) return;
        HealthData d = data();
        var s = event.getSound();
        if (d == null || s == null || s instanceof TickableSoundInstance || s.getSource() == SoundSource.MASTER || s.getSource() == SoundSource.MUSIC) return;
        float mul = 1f;
        if (d.tinnitusTicks > 0) mul *= 0.25f;
        if (d.concussionTicks > 0) mul *= 0.5f;
        if (d.shockTicks > 0) mul *= 0.45f;
        if (d.inComa()) mul *= 0.2f;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null && p.getItemBySlot(EquipmentSlot.HEAD).is(Items.NETHERITE_HELMET) && s.getSource() == SoundSource.AMBIENT) mul *= 0.6f;
        if (mul < 1f) event.setSound(new MuffledSound(s, mul));
    }

    @SubscribeEvent
    public static void onInteract(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !event.isUseItem() || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty()) return;
        HealthData d = p.getData(ModAttachments.HEALTH);
        if (ClientFx.extracting) { event.setCanceled(true); event.setSwingHand(false); return; }
        if (!d.anyArrow() || d.treatPart >= 0) return;
        int best = -1;
        for (int i = 0; i < HealthData.N; i++) if (d.arrows[i] > 0 && (best < 0 || d.hp[i] > d.hp[best])) best = i;
        HealthScreen.lastTreatStack = new net.minecraft.world.item.ItemStack(Items.ARROW);
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new com.scypter.shealthsystem.network.TreatPayload(SurvivalHandler.ARROW_SLOT, best));
        ClientFx.extracting = true;
        ClientFx.pulling = true;
        ClientFx.extractStart = p.tickCount;
        event.setCanceled(true);
        event.setSwingHand(false);
    }

    private static final net.minecraft.sounds.SoundEvent[] HALLUCINATIONS = {
            SoundEvents.ZOMBIE_AMBIENT, SoundEvents.ZOMBIE_STEP, SoundEvents.CREEPER_PRIMED, SoundEvents.SKELETON_STEP,
            SoundEvents.SPIDER_STEP, SoundEvents.SKELETON_AMBIENT, SoundEvents.ZOMBIE_STEP};

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        ClientFx.tick();
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.isPaused()) return;
        while (ModKeys.OPEN_HEALTH.consumeClick()) if (mc.screen == null) mc.setScreen(new HealthScreen());
        HealthData d = p.getData(ModAttachments.HEALTH);
        if (p.isCreative() || p.isSpectator()) { prevVel = p.getDeltaMovement(); return; }

        if (!d.canSprint(p.getFoodData().getFoodLevel())) {
            mc.options.keySprint.setDown(false);
            if (p.isSprinting()) p.setSprinting(false);
        }
        SurvivalHandler.applyModifiers(p, d);

        float amp = swayAmplitude(p, d);
        if (amp > 0.05f && p.isUsingItem()) {
            float t = p.tickCount / 20f;
            p.setYRot(p.getYRot() + Mth.sin(t * 1.9f) * amp * 0.12f);
            p.setXRot(Mth.clamp(p.getXRot() + Mth.cos(t * 1.4f) * amp * 0.09f, -90f, 90f));
        }

        float k = 0;
        int legs = 0;
        for (BodyPart leg : new BodyPart[]{BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG})
            if (d.legImpaired(leg) || d.frac(leg) < 0.5f || d.freshWound[leg.ordinal()] > 0) legs++;
        k += legs * 0.15f;
        if (d.weightZone() == WeightZone.YELLOW) k += 0.15f;
        if (d.weightZone() == WeightZone.RED) k += 0.3f;
        if (!p.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && d.weight > 20f) k += 0.05f;
        k = Math.min(0.55f, k);
        Vec3 v = p.getDeltaMovement();
        if (k > 0 && p.onGround()) {
            p.setDeltaMovement(Mth.lerp(k, v.x, prevVel.x), v.y, Mth.lerp(k, v.z, prevVel.z));
        }
        prevVel = p.getDeltaMovement();

        if (ClientFx.extracting) {
            boolean started = p.tickCount - ClientFx.extractStart > 10;
            if (!p.isShiftKeyDown() || started && d.treatPart < 0) {
                if (d.treatPart >= 0) net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new com.scypter.shealthsystem.network.TreatPayload(-1, 0));
                ClientFx.extracting = false;
            } else {
                boolean hold = mc.options.keyUse.isDown();
                if (hold != ClientFx.pulling) {
                    ClientFx.pulling = hold;
                    net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new com.scypter.shealthsystem.network.TreatPayload(com.scypter.shealthsystem.network.TreatPayload.PULL, hold ? 1 : 0));
                }
            }
        }

        float fat = d.fatigue();
        if (fat > 0.25f && mc.level != null && (mc.level.getMaxLocalRawBrightness(p.blockPosition()) < 7 || mc.level.isDarkOutside())
                && p.getRandom().nextFloat() < fat / 500f) {
            var r = p.getRandom();
            double ang = r.nextDouble() * Math.PI * 2, dist = 4 + r.nextDouble() * 8;
            playingOwn = true;
            mc.level.playLocalSound(p.getX() + Math.cos(ang) * dist, p.getY(), p.getZ() + Math.sin(ang) * dist,
                    HALLUCINATIONS[r.nextInt(HALLUCINATIONS.length)], SoundSource.HOSTILE, 0.8f, 0.9f + r.nextFloat() * 0.2f, false);
            playingOwn = false;
        }

        if (d.tinnitusTicks > 0 && p.tickCount % 8 == 0) {
            float vol = Math.min(0.6f, d.tinnitusTicks / 250f + 0.08f);
            playingOwn = true;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.TINNITUS.get(), 1.0f, vol));
            playingOwn = false;
        }

        float hpFrac = d.totalHp() / d.totalMax();
        int beat = d.overdosed() ? 9 : d.shockTicks > 0 ? 14 : hpFrac < 0.25f ? 16 : hpFrac < 0.45f ? 24 : 0;
        if (beat > 0 && p.tickCount % beat == 0) {
            playingOwn = true;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HEARTBEAT.get(), 1.0f, hpFrac < 0.25f ? 0.9f : 0.5f));
            playingOwn = false;
        }
    }

    private ClientEvents() {}
}
