package com.scypter.shealthsystem.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.registry.ModAttachments;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.player.PlayerModelType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

@EventBusSubscriber(modid = SHealthSystem.MODID, value = Dist.CLIENT)
public final class BackpackLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier TEX = SHealthSystem.id("textures/entity/backpack.png");
    private static final ContextKey<Boolean> WORN = new ContextKey<>(SHealthSystem.id("backpack"));
    private final ModelPart model = mesh().bakeRoot();

    public BackpackLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) { super(parent); }

    private static LayerDefinition mesh() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition root = m.getRoot();
        root.addOrReplaceChild("bag", CubeListBuilder.create().texOffs(0, 0).addBox(-4f, 0.5f, 2.6f, 8, 10, 4), PartPose.ZERO);
        root.addOrReplaceChild("flap", CubeListBuilder.create().texOffs(0, 16).addBox(-4.5f, 0f, 2.1f, 9, 3, 5), PartPose.ZERO);
        root.addOrReplaceChild("pocket", CubeListBuilder.create().texOffs(30, 0).addBox(-3f, 5.5f, 6.6f, 6, 4, 2), PartPose.ZERO);
        root.addOrReplaceChild("strap_l", CubeListBuilder.create().texOffs(48, 0).addBox(-3f, 0f, -2.6f, 1, 8, 1), PartPose.ZERO);
        root.addOrReplaceChild("strap_r", CubeListBuilder.create().texOffs(48, 0).addBox(2f, 0f, -2.6f, 1, 8, 1), PartPose.ZERO);
        return LayerDefinition.create(m, 64, 32);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !Boolean.TRUE.equals(state.getRenderData(WORN))) return;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        if (!state.chestEquipment.isEmpty()) pose.translate(0, 0, 0.0625f);
        out.submitModelPart(model, pose, RenderTypes.entityCutout(TEX), light, OverlayTexture.NO_OVERLAY, null);
        pose.popPose();
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerModelType type : event.getSkins()) {
            AvatarRenderer<net.minecraft.client.player.AbstractClientPlayer> r = event.getPlayerRenderer(type);
            if (r != null) r.addLayer(new BackpackLayer(r));
        }
    }

    @SubscribeEvent
    public static void stateModifiers(RegisterRenderStateModifiersEvent event) {

        @SuppressWarnings({"unchecked", "rawtypes"})
        Class<AvatarRenderer<?>> cls = (Class) AvatarRenderer.class;
        event.<net.minecraft.world.entity.Entity, AvatarRenderState>registerEntityModifier(cls, (e, s) -> {
            if (e instanceof net.minecraft.world.entity.player.Player p) s.setRenderData(WORN, p.getData(ModAttachments.GEAR).hasBackpack());
        });
    }
}
