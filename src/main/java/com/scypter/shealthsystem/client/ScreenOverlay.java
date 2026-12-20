package com.scypter.shealthsystem.client;

import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.registry.ModAttachments;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.Mth;

public final class ScreenOverlay {
    private static float tunnel, pain, lowHp, shock, conc, fever, anemia, virus, nausea, aber, overdose, heat, cold, withdraw, coma;
    private static long last;

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator() || mc.player.isCreative()) return;
        HealthData d = mc.player.getData(ModAttachments.HEALTH);
        int w = g.guiWidth(), h = g.guiHeight();
        long now = System.currentTimeMillis();
        float dt = last == 0 ? 0 : Math.min(0.1f, (now - last) / 1000f);
        last = now;
        float time = (now % 3_600_000L) / 1000f;

        float tTunnel = d.hydration < 25f ? 0.35f + 0.65f * (25f - d.hydration) / 25f : 0f;

        if (d.stress > 75f) tTunnel = Math.max(tTunnel, (float) Math.floor((d.stress - 75f) / 25f * 5f) / 5f * 0.75f + 0.15f);
        float tPain = 0f;
        if (!d.painSuppressed()) {
            for (BodyPart p : BodyPart.VALUES) {
                int i = p.ordinal();
                if (d.blacked(p)) tPain += 0.6f;
                else if (d.fracture[i]) tPain += 0.35f;
                if (d.heavyBleed[i]) tPain += 0.12f;
            }
            tPain = Math.min(1f, tPain);
        }
        float hpFrac = d.totalHp() / d.totalMax();
        float tLow = hpFrac < 0.45f ? (0.45f - hpFrac) / 0.45f : 0f;

        tunnel = Mth.approach(tunnel, tTunnel, dt * 0.6f);
        pain = Mth.approach(pain, tPain, dt * 0.8f);
        lowHp = Mth.approach(lowHp, tLow, dt * 0.8f);
        shock = Mth.approach(shock, d.shockTicks > 0 ? 1f : 0f, dt * (d.shockTicks > 0 ? 4f : 0.7f));
        conc = Mth.approach(conc, d.concussionTicks > 0 ? 1f : 0f, dt * 2f);
        fever = Mth.approach(fever, d.feverish() ? 1f : 0f, dt * 0.5f);
        anemia = Mth.approach(anemia, d.blood < 70f ? (70f - d.blood) / 70f : 0f, dt * 0.4f);
        virus = Mth.approach(virus, d.zombieStage >= 3 ? 1f : 0f, dt * 0.3f);
        float tNausea = d.poisonTicks > 0 ? 1f : d.postShockTicks > 0 ? 0.4f : d.concussionTicks > 0 ? 0.5f : 0f;
        nausea = Mth.approach(nausea, tNausea, dt * 0.5f);
        float tAber = Math.max(d.tinnitusTicks > 0 ? 0.8f : 0f, Math.max(d.concussionTicks > 0 ? 0.6f : 0f, d.shockTicks > 0 ? 0.5f : 0f));
        aber = Mth.approach(aber, tAber, dt * 1.5f);

        overdose = Mth.approach(overdose, d.overdosed() ? Math.min(1f, 0.6f + (d.toxicity - 60f) / 100f) : 0f, dt * 0.5f);
        var pl = mc.player;
        boolean hotWorld = pl.level().dimension() == net.minecraft.world.level.Level.NETHER || pl.level().getBiome(pl.blockPosition()).value().getBaseTemperature() >= 1.5f;
        float tHeat = hotWorld && pl.isSprinting() ? 0.25f * com.scypter.shealthsystem.event.Environment.heavyArmor(pl) : 0f;
        heat = Mth.approach(heat, Math.min(1f, tHeat), dt * (tHeat > heat ? 0.15f : 0.4f));
        cold = Mth.approach(cold, Mth.clamp((35.9f - d.bodyTemp) / 2.4f, 0f, 1f), dt * 0.3f);
        withdraw = Mth.approach(withdraw, d.withdrawal(), dt * 0.3f);
        coma = Mth.approach(coma, d.inComa() ? 1f : 0f, dt * (d.inComa() ? 1.5f : 0.4f));

        float black = 0f;
        if (ClientFx.faintTicks > 0) {
            float k = 1f - ClientFx.faintTicks / (float) ClientFx.faintMax;
            black = Mth.clamp(k < 0.2f ? k / 0.2f : 1f - (k - 0.2f) / 0.8f, 0f, 1f) * 0.96f;
        }
        if (ClientFx.blinkTicks > 0) black = Math.max(black, ClientFx.blinkTicks / (float) ClientFx.blinkMax);
        if (coma > 0.01f) black = Math.max(black, coma * (0.9f + 0.06f * Mth.sin(time * 0.8f)));
        float beatHz = overdose > 0.01f ? 2.3f : lowHp > 0.01f ? 1.4f + lowHp : pain > 0.01f ? 1.1f : 0.9f + 0.6f * tunnel;
        float sBeat = pulse(time, beatHz);
        float sThrob = 0.5f + 0.5f * Mth.sin(time * (1.6f + 1.4f * tunnel));
        float concFlash = conc * (0.5f + 0.5f * Mth.sin(time * 3.2f)) * 0.5f;
        float[] fx = {
                tunnel, Math.min(1f, anemia * 1.1f), conc * 0.8f + shock * 0.35f, time,
                pain, lowHp, fever, virus,
                aber, black, sBeat, nausea,
                shock, sThrob, concFlash, w / (float) Math.max(1, h),
                overdose, heat, cold, withdraw};
        boolean any = false;
        for (int i = 0; i < 20; i++) if (i != 3 && i != 10 && i != 13 && i != 15 && fx[i] > 0.003f) { any = true; break; }
        if (any && BodyShader.apply(fx)) return;
        if (!any) return;

        if (pain > 0.01f) {
            float beat = pulse(time, 1.1f);
            float breathe = 0.5f + 0.5f * Mth.sin(time * 1.3f);
            vignette(g, w, h, 0x5A0606, (0.50f + 0.25f * beat + 0.1f * breathe) * pain, 1.55f - 0.3f * pain - 0.06f * beat - 0.04f * breathe);
        }
        if (lowHp > 0.01f) {
            float beat = pulse(time, 1.4f + lowHp);
            vignette(g, w, h, 0x600000, (0.25f + 0.2f * beat) * lowHp, 1.65f - 0.2f * lowHp);
        }
        if (fever > 0.01f) vignette(g, w, h, 0x7A2A08, (0.18f + 0.12f * pulse(time, 0.4f)) * fever, 1.7f);
        if (anemia > 0.01f) {

            g.fill(0, 0, w, h, (int) (150 * anemia) << 24 | 0x5E5E60);
            vignette(g, w, h, 0x000000, 0.35f + 0.45f * anemia, 1.7f - 0.3f * anemia);
        }
        if (virus > 0.01f) {
            float p = 0.5f + 0.5f * Mth.sin(time * 0.9f);
            vignette(g, w, h, 0x1E3A10, (0.35f + 0.25f * p) * virus, 1.5f - 0.1f * p);
        }
        if (shock > 0.01f) {
            g.fill(0, 0, w, h, (int) (95 * shock) << 24 | 0x6E6E72);
            vignette(g, w, h, 0x000000, 0.75f * shock, 1.35f);
        }
        if (conc > 0.01f) {
            float p = 0.5f + 0.5f * Mth.sin(time * 3.2f);
            vignette(g, w, h, 0xD8DCE6, (0.25f + 0.25f * p) * conc, 1.55f - 0.1f * p);
            g.fill(0, 0, w, h, (int) (22 * p * conc) << 24 | 0xFFFFFF);
        }
        if (tunnel > 0.01f) {

            float throb = 0.5f + 0.5f * Mth.sin(time * (1.6f + 1.4f * tunnel));
            float beat = pulse(time, 0.9f + 0.6f * tunnel);
            float size = 1.8f - 0.75f * tunnel - (0.08f + 0.10f * tunnel) * throb - 0.04f * beat;
            vignette(g, w, h, 0x000000, 0.55f + 0.4f * tunnel + 0.05f * beat, size);
        }
        if (d.frac(BodyPart.STOMACH) < 0.3f) g.fill(0, 0, w, h, 0x1470A020);

        if (ClientFx.faintTicks > 0) {

            float k = 1f - ClientFx.faintTicks / (float) ClientFx.faintMax;
            float a = k < 0.2f ? k / 0.2f : 1f - (k - 0.2f) / 0.8f;
            g.fill(0, 0, w, h, ((int) (245 * Mth.clamp(a, 0, 1))) << 24);
        }
        if (cold > 0.01f) vignette(g, w, h, 0xC8DCF0, 0.45f * cold, 1.6f - 0.3f * cold);
        if (coma > 0.01f) g.fill(0, 0, w, h, ((int) (235 * coma)) << 24);
        if (ClientFx.blinkTicks > 0) {
            float a = ClientFx.blinkTicks / (float) ClientFx.blinkMax;
            g.fill(0, 0, w, h, ((int) (255 * a)) << 24);
        }
    }

    private static float pulse(float t, float hz) {
        float ph = (t * hz) % 1f;
        float b1 = (float) Math.exp(-Math.pow((ph - 0.08f) / 0.05f, 2));
        float b2 = (float) Math.exp(-Math.pow((ph - 0.28f) / 0.06f, 2)) * 0.7f;
        return Math.min(1f, b1 + b2);
    }

    static void vignette(GuiGraphics g, int w, int h, int rgb, float strength, float size) {
        strength = Mth.clamp(strength, 0, 1);
        if (strength <= 0.005f) return;
        int color = Math.round(strength * 255) << 24 | rgb;

        g.pose().pushMatrix();
        g.pose().translate(w / 2f, h / 2f);
        g.pose().scale(size, size);
        int hw = (w + 1) / 2, hh = (h + 1) / 2;
        g.blit(RenderPipelines.GUI_TEXTURED, DollShapes.vignette(), -hw, -hh, 0, 0, hw * 2, hh * 2, 256, 256, 256, 256, color);
        if (size < 1.02f) {
            int far = Math.round(Math.max(w, h) / size) + 4;
            g.fill(-far, -far, far, -hh, color);
            g.fill(-far, hh, far, far, color);
            g.fill(-far, -hh, -hw, hh, color);
            g.fill(hw, -hh, far, hh, color);
        }
        g.pose().popMatrix();
    }

    private ScreenOverlay() {}
}
