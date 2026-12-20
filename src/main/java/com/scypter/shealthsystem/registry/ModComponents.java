package com.scypter.shealthsystem.registry;

import com.mojang.serialization.Codec;
import com.scypter.shealthsystem.SHealthSystem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModComponents {
    public static final DeferredRegister.DataComponents REGISTER = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SHealthSystem.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> MADE_AT = REGISTER.registerComponentType("made_at",
            b -> b.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    public record Blood(int type, String donor, boolean contaminated) {
        public static final Codec<Blood> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("type").forGetter(Blood::type),
                Codec.STRING.fieldOf("donor").forGetter(Blood::donor),
                Codec.BOOL.optionalFieldOf("contaminated", false).forGetter(Blood::contaminated)).apply(i, Blood::new));
        public static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, Blood> STREAM = net.minecraft.network.codec.StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Blood::type, ByteBufCodecs.STRING_UTF8, Blood::donor, ByteBufCodecs.BOOL, Blood::contaminated, Blood::new);
    }

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Blood>> BLOOD = REGISTER.registerComponentType("blood",
            b -> b.persistent(Blood.CODEC).networkSynchronized(Blood.STREAM));

    private ModComponents() {}
}
