package com.scypter.shealthsystem.client;

import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import static com.scypter.shealthsystem.client.UiKit.*;

public final class BodyRenderer {
    public static final int W = 60, H = 116;

    public static int[] partRect(BodyPart p, int ox, int oy, float s) {
        float[] b = DollShapes.BOX[p.ordinal()];
        float k = s * W / DollShapes.UW;
        return new int[]{ox + Math.round(b[0] * k), oy + Math.round(b[1] * k), ox + Math.round(b[2] * k), oy + Math.round(b[3] * k)};
    }

    public static BodyPart hit(double mx, double my, int ox, int oy, float s) {
        float k = s * W / DollShapes.UW;
        float ux = (float) ((mx - ox) / k), uy = (float) ((my - oy) / k);
        BodyPart best = null;
        float bestD = 2.5f;
        for (BodyPart p : BodyPart.VALUES) {
            float d = DollShapes.sdf(p, ux, uy);
            if (d < bestD) { bestD = d; best = p; }
        }
        return best;
    }

    public static void draw(GuiGraphics g, HealthData d, int ox, int oy, float s, float a, BodyPart highlight, boolean[] treatable, long timeMs) {
        int gs = Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
        int pw = Math.round(W * s * gs), ph = Math.round(H * s * gs);
        DollShapes.Baked baked = DollShapes.get(pw, ph);
        float upx = DollShapes.UW / pw;

        g.pose().pushMatrix();
        g.pose().translate(ox, oy);
        g.pose().scale(1f / gs, 1f / gs);
        for (BodyPart p : BodyPart.VALUES) {
            int i = p.ordinal();
            float[] b = DollShapes.BOX[i];
            float f = d.frac(p);
            boolean black = d.blacked(p);
            int col = hpColor(f);
            blit(g, baked.fill()[i], pw, ph, 0, alpha(black ? 0xFF16171A : darken(col, 0.30f), a));
            if (!black) {
                int top = Math.round((b[1] + (b[3] - b[1]) * (1f - f)) / upx);
                blit(g, baked.fill()[i], pw, ph, top, alpha(col, a));
            }
            int border = alpha(0xFF06070A, a);
            if (d.maxHp[i] < p.baseMax - 0.01f) border = alpha(0xFF8FA4FF, a);
            if (treatable != null && treatable[i]) border = alpha(GOOD, a * (0.55f + 0.45f * (float) Math.sin(timeMs / 180.0)));
            if (p == highlight) border = alpha(0xFFFFFFFF, a);
            blit(g, baked.outline()[i], pw, ph, 0, border);
        }
        g.pose().popMatrix();

        for (BodyPart p : BodyPart.VALUES) {
            int i = p.ordinal();
            int[] r = partRect(p, ox, oy, s);
            int cx = (r[0] + r[2]) / 2;
            boolean blink = (timeMs / (d.heavyBleed[i] ? 220 : 520)) % 2 == 0;
            if (d.blacked(p)) {
                int cy = (r[1] + r[3]) / 2, k = Math.max(2, Math.round(3 * s));
                for (int t = -k; t <= k; t++) {
                    rect(g, cx + t, cy + t, cx + t + 1, cy + t + 1, alpha(0xFFD03030, a));
                    rect(g, cx + t, cy - t, cx + t + 1, cy - t + 1, alpha(0xFFD03030, a));
                }
            }
            if (s >= 1.2f) {
                int n = (d.heavyBleed[i] || d.lightBleed[i] ? 1 : 0) + (d.fracture[i] ? 1 : 0) + (d.freshWound[i] > 0 ? 1 : 0)
                        + (d.burn[i] ? 1 : 0) + (d.arrows[i] > 0 ? 1 : 0);

                int mx = cx - 5, my = (r[1] + r[3]) / 2 - (n * 12 - 2) / 2;
                if (d.heavyBleed[i] || d.lightBleed[i]) {
                    if (blink || !d.heavyBleed[i]) badge(g, d.heavyBleed[i] ? StatusList.HEAVY_BLEED : StatusList.BLEED, mx, my, d.heavyBleed[i] ? 0xFFFF3B30 : 0xFFFF8A80, a);
                    my += 12;
                }
                if (d.fracture[i]) { badge(g, StatusList.FRACTURE, mx, my, 0xFFFFFFFF, a); my += 12; }
                if (d.freshWound[i] > 0) { badge(g, StatusList.TOURNIQUET, mx, my, 0xFFF0A040, a); my += 12; }
                if (d.burn[i]) { badge(g, StatusList.FEVER, mx, my, 0xFFFF9030, a); my += 12; }
                if (d.arrows[i] > 0) badge(g, StatusList.BLEED, mx, my, 0xFFE8C080, a);
            } else {
                int my = (r[1] + r[3]) / 2 - 1;
                if ((d.heavyBleed[i] && blink) || (d.lightBleed[i] && !d.heavyBleed[i])) rect(g, cx - 1, my, cx + 1, my + 2, alpha(d.heavyBleed[i] ? 0xFFFF2A20 : 0xFFFF8A80, a));
                if (d.fracture[i]) rect(g, cx - 1, my + 3, cx + 1, my + 5, alpha(0xFFFFFFFF, a));
                if (d.burn[i]) rect(g, cx - 1, my - 3, cx + 1, my - 1, alpha(0xFFFF9030, a));
                if (d.arrows[i] > 0) rect(g, cx - 1, my + 6, cx + 1, my + 8, alpha(0xFFE8C080, a));
            }
        }
    }

    private static void blit(GuiGraphics g, Identifier tex, int pw, int ph, int vFrom, int color) {
        if (vFrom >= ph) return;
        g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, vFrom, 0, vFrom, pw, ph - vFrom, pw, ph, color);
    }

    private static void badge(GuiGraphics g, int icon, int x, int y, int color, float a) {
        round(g, x - 1, y - 1, x + 11, y + 11, alpha(0xD0101215, a));
        icon(g, icon, x, y, alpha(color, a));
    }

    private BodyRenderer() {}
}
