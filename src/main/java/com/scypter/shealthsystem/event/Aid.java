package com.scypter.shealthsystem.event;

import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.item.MedicalItem;
import com.scypter.shealthsystem.network.InspectPayload;
import com.scypter.shealthsystem.network.TreatPayload;
import com.scypter.shealthsystem.registry.ModAttachments;
import com.scypter.shealthsystem.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Treating, examining and dragging other players. */
@EventBusSubscriber(modid = SHealthSystem.MODID)
public final class Aid {
    public static final int ARROW_SLOT = -4, CLOSE = -1, CANCEL = -5;
    private static final double REACH_SQR = 16, DRAG_SQR = 36;

    private record Watch(UUID target, boolean detailed) {}
    private static final Map<UUID, Watch> WATCHING = new HashMap<>();

    public static void examine(ServerPlayer viewer, ServerPlayer target, boolean detailed) {
        InspectPayload.send(viewer, target, detailed, false);
        if (viewer == target) return;
        WATCHING.put(viewer.getUUID(), new Watch(target.getUUID(), detailed));
        target.displayClientMessage(Component.translatable("msg.shealthsystem.being_examined", viewer.getName()), true);
    }

    public static boolean canAid(MedicalItem med, HealthData target, BodyPart part) {
        if (target.inComa() && (med.kind.anim == MedicalItem.Anim.PILLS || med.kind.anim == MedicalItem.Anim.DRINK)) return false;
        return med.canTreat(target, part);
    }

    public static void handle(ServerPlayer medic, int slot, int partId) {
        HealthData d = ModAttachments.get(medic);
        if (slot == CLOSE) { WATCHING.remove(medic.getUUID()); return; }
        if (slot == CANCEL) { if (d.treatTarget != null) TreatPayload.cancel(d); return; }
        Watch w = WATCHING.get(medic.getUUID());
        if (w == null || partId < 0 || partId >= BodyPart.VALUES.length || !medic.isAlive() || medic.isSpectator()) return;
        if (d.inComa() || d.treatSlot == SurvivalHandler.ARROW_SLOT || medic.isUsingItem()) return;
        ServerPlayer target = patient(medic, w.target);
        if (target == null) return;
        HealthData td = ModAttachments.get(target);
        BodyPart part = BodyPart.VALUES[partId];
        int ticks;
        MedicalItem med = null;
        Component what;
        if (slot == ARROW_SLOT) {
            if (td.arrows[partId] <= 0) return;
            ticks = 60;
            what = new ItemStack(net.minecraft.world.item.Items.ARROW).getHoverName();
        } else {
            var inv = medic.getInventory();
            if (slot < 0 || slot >= inv.getContainerSize() || !(inv.getItem(slot).getItem() instanceof MedicalItem m) || !canAid(m, td, part)) return;
            med = m;
            ticks = m.useTicks(medic);
            what = inv.getItem(slot).getHoverName();
            m.playStart(medic);
        }
        TreatPayload.cancel(d);
        d.treatTarget = target.getUUID();
        d.treatSlot = slot;
        d.treatItem = med;
        d.treatPart = partId;
        d.treatTotal = d.treatTicks = ticks;
        d.treatCritical = med == null || med.kind.critical();
        target.displayClientMessage(Component.translatable("msg.shealthsystem.being_treated", medic.getName(), what).withStyle(ChatFormatting.AQUA), true);
    }

    private static ServerPlayer patient(ServerPlayer medic, UUID id) {
        return near(medic, id, REACH_SQR);
    }

    private static ServerPlayer near(ServerPlayer p, UUID id, double sqr) {
        return p.level().getPlayerByUUID(id) instanceof ServerPlayer t && t != p && t.isAlive() && !t.isSpectator() && t.distanceToSqr(p) <= sqr ? t : null;
    }

    static void tickTreatment(ServerPlayer medic, HealthData d) {
        ServerPlayer target = patient(medic, d.treatTarget);
        if (target == null) {
            TreatPayload.cancel(d);
            medic.displayClientMessage(Component.translatable("msg.shealthsystem.target_moved").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (medic.isSprinting() || medic.isUsingItem()) { TreatPayload.cancel(d); return; }
        HealthData td = ModAttachments.get(target);
        BodyPart part = BodyPart.VALUES[d.treatPart];
        if (d.treatSlot == ARROW_SLOT) {
            if (td.arrows[d.treatPart] <= 0) { TreatPayload.cancel(d); return; }
            if (--d.treatTicks <= 0) {
                pullArrow(medic, target, td, part);
                TreatPayload.cancel(d);
            }
        } else {
            ItemStack stack = medic.getInventory().getItem(d.treatSlot);
            if (!(stack.getItem() instanceof MedicalItem med) || med != d.treatItem || !canAid(med, td, part)) { TreatPayload.cancel(d); return; }
            med.loopSound(medic, d.treatTotal - d.treatTicks);
            if (--d.treatTicks <= 0) {
                int slot = d.treatSlot;
                ItemStack result = med.applyTo(medic, target, stack, part);
                if (result != stack) medic.getInventory().setItem(slot, result);
                TreatPayload.cancel(d);
                DamageHandler.syncVanillaHealth(target, td);
            }
        }
        if (d.treatTicks % 5 == 0) d.dirty = true;
    }

    private static void pullArrow(ServerPlayer medic, ServerPlayer target, HealthData td, BodyPart part) {
        int i = part.ordinal();
        td.arrows[i]--;
        td.damage(part, Math.min(2f, Math.max(0f, td.hp[i] - 1f)));
        if (target.getRandom().nextFloat() < 0.3f) td.lightBleed[i] = true;
        td.dirty = true;
        DamageHandler.syncVanillaHealth(target, td);
        target.level().playSound(null, target.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1f, 0.7f);
        if (!td.inComa()) target.level().playSound(null, target.blockPosition(), ModSounds.PAIN.get(), SoundSource.PLAYERS, 0.9f, 1f);
        Advancements.grant(medic, "arrow");
        Advancements.grant(medic, "helper");
    }

    public static void toggleDrag(ServerPlayer carrier, ServerPlayer target) {
        HealthData d = ModAttachments.get(carrier);
        if (d.dragTarget != null) { stopDrag(carrier, d); return; }
        for (ServerPlayer o : carrier.level().players()) if (target.getUUID().equals(ModAttachments.get(o).dragTarget)) return;
        d.dragTarget = target.getUUID();
        carrier.displayClientMessage(Component.translatable("msg.shealthsystem.drag_start", target.getName()).withStyle(ChatFormatting.YELLOW), true);
        carrier.level().playSound(null, carrier.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8f, 0.8f);
    }

    private static void stopDrag(ServerPlayer carrier, HealthData d) {
        d.dragTarget = null;
        carrier.displayClientMessage(Component.translatable("msg.shealthsystem.drag_stop").withStyle(ChatFormatting.GRAY), true);
    }

    private static void drag(ServerPlayer carrier, HealthData d) {
        ServerPlayer target = near(carrier, d.dragTarget, DRAG_SQR);
        if (target == null || !ModAttachments.get(target).inComa() || d.inComa() || carrier.isSprinting() || carrier.isSpectator()) {
            stopDrag(carrier, d);
            return;
        }
        Vec3 to = carrier.position().subtract(target.position());
        double flat = to.horizontalDistance();
        if (flat < 1.4 && Math.abs(to.y) < 0.6) return;
        double pull = flat < 1.4 ? 0 : Math.min(0.4, (flat - 1.2) * 0.4) / flat;
        double y = to.y > 0.05 && carrier.onGround() ? Math.min(0.42, 0.15 + to.y * 0.4) : target.onGround() ? 0 : -0.3;
        target.setDeltaMovement(to.x * pull, y, to.z * pull);
        target.hurtMarked = true;
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        HealthData d = ModAttachments.get(p);
        if (!p.isAlive()) { d.dragTarget = null; WATCHING.remove(p.getUUID()); return; }
        if (d.dragTarget != null) drag(p, d);
        if (p.tickCount % 10 != 0) return;
        Watch w = WATCHING.get(p.getUUID());
        if (w == null) return;
        ServerPlayer target = patient(p, w.target);
        if (target == null) WATCHING.remove(p.getUUID());
        else InspectPayload.send(p, target, w.detailed, true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        WATCHING.remove(event.getEntity().getUUID());
    }

    private Aid() {}
}
