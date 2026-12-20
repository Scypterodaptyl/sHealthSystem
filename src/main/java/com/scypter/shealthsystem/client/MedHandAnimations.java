package com.scypter.shealthsystem.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.scypter.shealthsystem.item.MedicalItem;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

public final class MedHandAnimations implements IClientItemExtensions {
    public static final MedHandAnimations INSTANCE = new MedHandAnimations();

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partial, float equip, float swing) {
        if (!(stack.getItem() instanceof MedicalItem med) || med.kind.anim == MedicalItem.Anim.DRINK) return false;
        if (!player.isUsingItem() || player.getUseItem() != stack) return false;

        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        int total = stack.getUseDuration(player);
        float elapsed = total - player.getUseItemRemainingTicks() + partial;
        float p = Mth.clamp(elapsed / Math.max(1, total), 0, 1);
        float in = Mth.clamp(elapsed / 6f, 0, 1);
        in = in * in * (3 - 2 * in);
        float t = elapsed;

        pose.translate(side * 0.56f, -0.52f, -0.72f);

        switch (med.kind.anim) {
            case BANDAGE -> {

                pose.translate(side * -0.28f * in, (0.08f + Mth.sin(t * 0.55f) * 0.07f) * in, (Mth.cos(t * 0.55f) * 0.07f + 0.05f) * in);
                pose.mulPose(Axis.YP.rotationDegrees(side * 35f * in));
                pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.55f) * 25f * in));
                pose.mulPose(Axis.XP.rotationDegrees(-15f * in));
            }
            case TOURNIQUET -> {

                float saw = (t % 12f) / 12f;
                float pull = saw < 0.25f ? saw / 0.25f : 1f - (saw - 0.25f) / 0.75f;
                pose.translate(side * -0.25f * in, (0.05f + pull * 0.12f) * in, 0.1f * in);
                pose.mulPose(Axis.XP.rotationDegrees((-30f - pull * 25f) * in));
                pose.mulPose(Axis.ZP.rotationDegrees(side * (10f + pull * 15f) * in));
            }
            case SPLINT -> {

                float press = Math.abs(Mth.sin(t * 0.35f));
                pose.translate(side * -0.18f * in, (-0.22f - press * 0.06f) * in, 0.08f * in);
                pose.mulPose(Axis.XP.rotationDegrees(45f * in));
                pose.mulPose(Axis.YP.rotationDegrees(side * 20f * in));
            }
            case INJECT -> {

                if (p < 0.45f) {
                    float k = p / 0.45f;
                    pose.translate(side * -0.12f * k, 0.12f * k * in, 0.05f * k);
                    pose.mulPose(Axis.XP.rotationDegrees(-50f * k * in));
                    pose.mulPose(Axis.ZP.rotationDegrees(side * 20f * k));
                } else {
                    float k = Mth.clamp((p - 0.45f) / 0.12f, 0, 1);
                    k = k * k;
                    pose.translate(side * -0.12f, 0.12f - 0.45f * k, 0.05f + 0.12f * k);
                    pose.mulPose(Axis.XP.rotationDegrees(-50f + 130f * k));
                    pose.mulPose(Axis.ZP.rotationDegrees(side * 20f));
                    if (k >= 1f) pose.translate(0, Mth.sin(t * 3f) * 0.006f, 0);
                }
            }
            case PILLS -> {

                float shake = p < 0.7f ? Mth.sin(t * 2.6f) * 10f : 0f;
                float tip = p > 0.7f ? (p - 0.7f) / 0.3f : 0f;
                pose.translate(side * -0.34f * in, (0.22f + tip * 0.05f) * in, 0.22f * in);
                pose.mulPose(Axis.XP.rotationDegrees((-35f - tip * 50f) * in));
                pose.mulPose(Axis.ZP.rotationDegrees(shake * in));
            }
            case OINTMENT -> {

                pose.translate(side * (-0.2f + Mth.sin(t * 0.7f) * 0.1f) * in, (-0.05f + Mth.cos(t * 1.4f) * 0.02f) * in, 0.08f * in);
                pose.mulPose(Axis.XP.rotationDegrees(25f * in));
                pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.7f) * 12f * in));
            }
            case MEDKIT -> {

                float bob = Mth.sin(t * 0.4f) * 0.025f;
                float dip = Math.max(0f, Mth.sin(t * 0.25f)) * 0.06f;
                pose.translate(side * -0.3f * in, (0.06f + bob - dip) * in, 0.12f * in);
                pose.mulPose(Axis.XP.rotationDegrees((-20f + dip * 150f) * in));
                pose.mulPose(Axis.YP.rotationDegrees(side * 15f * in));
            }
            case SURGERY -> {

                float jx = Mth.sin(t * 2.1f) * 0.012f + Mth.sin(t * 5.3f) * 0.006f;
                float jy = Mth.cos(t * 1.7f) * 0.012f;
                float cut = Math.abs(Mth.sin(t * 0.3f));
                pose.translate((side * -0.32f + jx) * in, (-0.12f + jy - cut * 0.04f) * in, 0.05f * in);
                pose.mulPose(Axis.XP.rotationDegrees((35f + cut * 15f) * in));
                pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.9f) * 6f * in));
            }
            default -> {}
        }
        return true;
    }
}
