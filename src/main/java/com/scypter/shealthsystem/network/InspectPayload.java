package com.scypter.shealthsystem.network;

import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.registry.ModAttachments;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public record InspectPayload(String name, HealthData data, boolean detailed, int food) implements CustomPacketPayload {
    public static final Type<InspectPayload> TYPE = new Type<>(SHealthSystem.id("inspect"));
    public static final StreamCodec<RegistryFriendlyByteBuf, InspectPayload> CODEC = StreamCodec.of(
            (buf, p) -> { buf.writeUtf(p.name); p.data.write(buf); buf.writeBoolean(p.detailed); buf.writeVarInt(p.food); },
            buf -> new InspectPayload(buf.readUtf(), HealthData.read(buf), buf.readBoolean(), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void send(ServerPlayer viewer, ServerPlayer target, boolean detailed) {
        HealthData d = ModAttachments.get(target);
        PacketDistributor.sendToPlayer(viewer, new InspectPayload(target.getGameProfile().name(), d, detailed, target.getFoodData().getFoodLevel()));
        if (viewer != target) target.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.shealthsystem.being_examined", viewer.getName()), true);
    }
}
