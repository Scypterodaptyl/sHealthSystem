package com.scypter.shealthsystem.network;

import com.scypter.shealthsystem.SHealthSystem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record AidPayload(int slot, int part) implements CustomPacketPayload {
    public static final Type<AidPayload> TYPE = new Type<>(SHealthSystem.id("aid"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AidPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AidPayload::slot, ByteBufCodecs.VAR_INT, AidPayload::part, AidPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
