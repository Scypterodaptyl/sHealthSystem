package com.scypter.shealthsystem.network;

import com.scypter.shealthsystem.SHealthSystem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = SHealthSystem.MODID)
public final class ModNetwork {
    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("3").playToClient(ScreenFxPayload.TYPE, ScreenFxPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.scypter.shealthsystem.client.ClientFx.handle(payload)))
                .playToClient(InspectPayload.TYPE, InspectPayload.CODEC,
                        (payload, ctx) -> ctx.enqueueWork(() -> com.scypter.shealthsystem.client.InspectScreen.open(payload)))
                .playToServer(TreatPayload.TYPE, TreatPayload.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> TreatPayload.handle(payload, ctx)))
                .playToServer(AidPayload.TYPE, AidPayload.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer p) com.scypter.shealthsystem.event.Aid.handle(p, payload.slot(), payload.part());
                }))
                .playToServer(GiveUpPayload.TYPE, GiveUpPayload.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer p) com.scypter.shealthsystem.event.Hardcore.giveUp(p);
                }));
    }

    public static void fx(net.minecraft.server.level.ServerPlayer p, int kind, int ticks) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new ScreenFxPayload(kind, ticks));
    }

    private ModNetwork() {}
}
