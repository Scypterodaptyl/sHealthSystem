package com.scypter.shealthsystem.network;

import com.scypter.shealthsystem.SHealthSystem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ScreenFxPayload(int kind, int ticks) implements CustomPacketPayload {
    public static final int HEADSHOT_BLINK = 0;
    public static final int PAIN_FLASH = 1;
    public static final int FAINT = 2;
    public static final int COUGH = 3;

    public static final int SEARCH = 4;

    public static final Type<ScreenFxPayload> TYPE = new Type<>(SHealthSystem.id("screen_fx"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScreenFxPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ScreenFxPayload::kind,
            ByteBufCodecs.VAR_INT, ScreenFxPayload::ticks,
            ScreenFxPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
