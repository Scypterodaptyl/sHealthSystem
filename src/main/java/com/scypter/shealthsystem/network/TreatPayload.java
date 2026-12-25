package com.scypter.shealthsystem.network;

import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.item.MedicalItem;
import com.scypter.shealthsystem.registry.ModAttachments;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TreatPayload(int slot, int part) implements CustomPacketPayload {
    public static final Type<TreatPayload> TYPE = new Type<>(SHealthSystem.id("treat"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TreatPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TreatPayload::slot, ByteBufCodecs.VAR_INT, TreatPayload::part, TreatPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(TreatPayload msg, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player) || !player.isAlive()) return;
        HealthData d = ModAttachments.get(player);
        d.dirty = true;
        if (msg.slot == PULL) {
            if (d.treatSlot == com.scypter.shealthsystem.event.SurvivalHandler.ARROW_SLOT) d.pulling = msg.part == 1;
            return;
        }
        if (msg.slot == -1) { cancel(d); return; }
        if (d.treatSlot == com.scypter.shealthsystem.event.SurvivalHandler.ARROW_SLOT) return;
        if (player.isUsingItem() || msg.part < 0 || msg.part >= BodyPart.VALUES.length) return;
        if (msg.slot == com.scypter.shealthsystem.event.SurvivalHandler.ARROW_SLOT) {
            if (d.arrows[msg.part] <= 0) return;
            d.treatTarget = null;
            d.treatSlot = msg.slot;
            d.treatPart = msg.part;
            boolean weak = !d.painSuppressed() && (d.armImpaired(BodyPart.LEFT_ARM) || d.armImpaired(BodyPart.RIGHT_ARM));
            d.treatTotal = d.treatTicks = weak ? 90 : 60;
            d.tension = 0;
            d.pulling = true;
            d.holdTicks = d.restTicks = 0;
            d.pullProgress = 0;
            d.lastYaw = player.getYRot();
            d.lastPitch = player.getXRot();
            d.treatCritical = true;
            player.level().playSound(null, player.blockPosition(), com.scypter.shealthsystem.registry.ModSounds.PAIN.get(), net.minecraft.sounds.SoundSource.PLAYERS, 0.7f, 1.05f);
            return;
        }
        var inv = player.getInventory();
        if (msg.slot < 0 || msg.slot >= inv.getContainerSize()) return;
        var stack = inv.getItem(msg.slot);
        if (!(stack.getItem() instanceof MedicalItem med)) return;
        BodyPart part = BodyPart.VALUES[msg.part];
        if (!med.canTreat(d, part)) return;
        d.treatTarget = null;
        d.treatSlot = msg.slot;
        d.treatItem = med;
        d.treatPart = msg.part;
        d.treatTotal = d.treatTicks = med.useTicks(player);
        d.treatCritical = med.kind.critical();
        med.playStart(player);
    }

    public static final int PULL = -3;

    public static void cancel(HealthData d) {
        d.tension = 0;
        d.pulling = false;
        d.treatSlot = d.treatPart = -1;
        d.treatTicks = d.treatTotal = 0;
        d.treatCritical = false;
        d.treatHotbar = -1;
        d.treatTarget = null;
        d.dirty = true;
    }
}
