package com.scypter.shealthsystem.client;

import com.scypter.shealthsystem.SHealthSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public final class UiKit {
    public static final Identifier ICONS = SHealthSystem.id("textures/gui/icons.png");
    public static final int ICON = 10, ICON_COUNT = 16;

    public static final int BG = 0xE612151A, PANEL = 0xF01B1F25, PANEL_2 = 0xF0232830, LINE = 0xFF333A44,
            TEXT = 0xFFE8E6E1, MUTED = 0xFF8C939D, ACCENT = 0xFFC9B47A, GOOD = 0xFF6FD08C, WARN = 0xFFF0B44C, BAD = 0xFFE5534B;

    public static int alpha(int argb, float a) {
        int al = Math.round(((argb >>> 24) & 0xFF) * Mth.clamp(a, 0, 1));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    public static void rect(GuiGraphics g, int x1, int y1, int x2, int y2, int c) {
        if (x2 > x1 && y2 > y1) g.fill(x1, y1, x2, y2, c);
    }

    public static void round(GuiGraphics g, int x1, int y1, int x2, int y2, int c) {
        rect(g, x1 + 1, y1, x2 - 1, y2, c);
        rect(g, x1, y1 + 1, x1 + 1, y2 - 1, c);
        rect(g, x2 - 1, y1 + 1, x2, y2 - 1, c);
    }

    public static void outline(GuiGraphics g, int x1, int y1, int x2, int y2, int c) {
        rect(g, x1 + 1, y1, x2 - 1, y1 + 1, c);
        rect(g, x1 + 1, y2 - 1, x2 - 1, y2, c);
        rect(g, x1, y1 + 1, x1 + 1, y2 - 1, c);
        rect(g, x2 - 1, y1 + 1, x2, y2 - 1, c);
    }

    public static void panel(GuiGraphics g, int x1, int y1, int x2, int y2, int fill, int border) {
        round(g, x1, y1, x2, y2, fill);
        outline(g, x1, y1, x2, y2, border);
    }

    public static void bar(GuiGraphics g, int x, int y, int w, int h, float frac, int color, float a) {
        rect(g, x, y, x + w, y + h, alpha(0xFF0C0E11, a));
        int fw = Math.round(w * Mth.clamp(frac, 0, 1));
        rect(g, x, y, x + fw, y + h, alpha(color, a));
        if (fw > 0 && h > 2) rect(g, x, y, x + fw, y + 1, alpha(0x40FFFFFF, a));
    }

    public static void icon(GuiGraphics g, int index, int x, int y, int tint) {
        g.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, index * ICON, 0, ICON, ICON, ICON * ICON_COUNT, ICON, tint);
    }

    public static int hpColor(float f) {
        f = Mth.clamp(f, 0, 1);
        int[][] stops = {{0x1A, 0x1A, 0x1A}, {0xD9, 0x3B, 0x36}, {0xEE, 0x86, 0x2E}, {0xE9, 0xCB, 0x3D}, {0x6F, 0xC9, 0x6A}};
        float[] at = {0f, 0.25f, 0.45f, 0.65f, 0.75f};
        if (f >= at[4]) return 0xFF6FC96A;
        for (int k = 0; k < 4; k++) {
            if (f <= at[k + 1]) {
                float t = (f - at[k]) / (at[k + 1] - at[k]);
                int r = (int) Mth.lerp(t, stops[k][0], stops[k + 1][0]);
                int gg = (int) Mth.lerp(t, stops[k][1], stops[k + 1][1]);
                int b = (int) Mth.lerp(t, stops[k][2], stops[k + 1][2]);
                return 0xFF000000 | r << 16 | gg << 8 | b;
            }
        }
        return 0xFF6FC96A;
    }

    public static int darken(int argb, float k) {
        int r = (int) (((argb >> 16) & 0xFF) * k), gg = (int) (((argb >> 8) & 0xFF) * k), b = (int) ((argb & 0xFF) * k);
        return (argb & 0xFF000000) | r << 16 | gg << 8 | b;
    }

    public static float fit(int width, int height, int w, int h) {
        return Math.min(1f, Math.min(width / (w + 4f), height / (h + 4f)));
    }

    private UiKit() {}
}
