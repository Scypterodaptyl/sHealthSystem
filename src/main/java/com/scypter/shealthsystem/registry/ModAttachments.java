package com.scypter.shealthsystem.registry;

import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.body.HealthData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> REGISTER =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, SHealthSystem.MODID);

    private static final StreamCodec<RegistryFriendlyByteBuf, HealthData> CODEC =
            StreamCodec.of((buf, d) -> d.write(buf), HealthData::read);

    public static final Supplier<AttachmentType<HealthData>> HEALTH = REGISTER.register("health",
            () -> AttachmentType.serializable(HealthData::new)
                    .sync((holder, to) -> holder == to, CODEC)
                    .build());

    public static final Supplier<AttachmentType<com.scypter.shealthsystem.gear.Gear>> GEAR = REGISTER.register("gear",
            () -> AttachmentType.serializable(com.scypter.shealthsystem.gear.Gear::new)
                    .sync(com.scypter.shealthsystem.gear.Gear.SYNC)
                    .build());

    public static HealthData get(Player p) {
        return p.getData(HEALTH);
    }

    private ModAttachments() {}
}
