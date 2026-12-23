package com.scypter.shealthsystem.network;

import com.scypter.shealthsystem.SHealthSystem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record GiveUpPayload() implements CustomPacketPayload {
    public static final GiveUpPayload INSTANCE = new GiveUpPayload();
    public static final Type<GiveUpPayload> TYPE = new Type<>(SHealthSystem.id("give_up"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GiveUpPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
