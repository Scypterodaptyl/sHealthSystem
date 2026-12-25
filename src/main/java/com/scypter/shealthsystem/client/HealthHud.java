package com.scypter.shealthsystem.client;

import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.body.WeightZone;
import com.scypter.shealthsystem.registry.ModAttachments;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.List;

import static com.scypter.shealthsystem.client.UiKit.*;

public final class HealthHud {
    private static float alpha = 1f;
    private static long lastFrame;
    private static float lastTotal = -1;
    private static long lastChange;

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator() || mc.screen instanceof HealthScreen) return;
        HealthData d = mc.player.getData(ModAttachments.HEALTH);
        Font font = mc.font;
        int food = mc.player.getFoodData().getFoodLevel();
        long now = System.currentTimeMillis();
        List<StatusList.Entry> statuses = StatusList.collect(d, food);

        float total = d.totalHp();
        if (Math.abs(total - lastTotal) > 0.01f) { lastTotal = total; lastChange = now; }
        boolean attention = total < d.totalMax() - 0.5f || !statuses.isEmpty() || d.legStamina < 99f || d.armStamina < 99f
                || d.hydration < 50f || food <= 14 || d.treatTicks > 0 || d.weightZone() != WeightZone.GREEN
                || now - lastChange < 5000 || ModKeys.SHOW_STATUS.isDown();
        float dt = lastFrame == 0 ? 0 : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        alpha = Mth.approach(alpha, attention ? 1f : 0f, dt * (attention ? 6f : 1.5f));

        renderTreatment(g, font, d, mc);

        int w = 168, h = 70, x = 0, y = 0;
        var corner = ClientConfig.CORNER.get();
        float scale = (float) (double) ClientConfig.SCALE.get();
        int ox = ClientConfig.X.get(), oy = ClientConfig.Y.get();
        if (!corner.top() && ClientConfig.AUTO_FIT.get()) {
            float free = g.guiWidth() / 2f - 95 - ox;
            scale = Math.min(scale, Math.max(Math.min(scale, 0.6f), free / w));
            if (scale * w > free) oy = Math.max(oy, 62);
        }
        g.pose().pushMatrix();
        g.pose().translate(corner.right() ? g.guiWidth() - ox - w * scale : ox, corner.top() ? oy : g.guiHeight() - oy - h * scale);
        g.pose().scale(scale, scale);

        if (alpha > 0.02f) {
            float a = alpha;
            panel(g, x, y, x + w, y + h, alpha(0xC0101317, a), alpha(0x60FFFFFF, a * 0.25f));
            rect(g, x + 1, y, x + 3, y + h, alpha(hpColor(total / d.totalMax()), a));

            BodyRenderer.draw(g, d, x + 8, y + 6, 0.53f, a, null, null, now);

            int cx = x + 46;
            g.pose().pushMatrix();
            g.pose().translate(cx, y + 6);
            g.pose().scale(1.5f, 1.5f);
            g.drawString(font, String.valueOf(Math.round(total)), 0, 0, alpha(TEXT, a), true);
            g.pose().popMatrix();
            int tw = Math.round(font.width(String.valueOf(Math.round(total))) * 1.5f);
            g.drawString(font, "/" + Math.round(d.totalMax()), cx + tw + 2, y + 10, alpha(MUTED, a), false);

            int by = y + 23;
            row(g, font, cx, by, "water", d.hydration / 100f, Math.round(d.hydration), d.hydration < 25 ? BAD : 0xFF5DB8E8, a, x + w - 6);
            row(g, font, cx, by + 11, "food", food / 20f, food * 5, food <= 6 ? BAD : 0xFFE0A050, a, x + w - 6);
            row(g, font, cx, by + 22, "legs", d.legStamina / 100f, Math.round(d.legStamina), d.legsExhausted ? BAD : 0xFFE6D06A, a, x + w - 6);
            row(g, font, cx, by + 33, "arms", d.armStamina / 100f, Math.round(d.armStamina), d.armStamina < 15 ? BAD : 0xFF8AB4F8, a, x + w - 6);

            WeightZone wz = d.weightZone();
            int wc = wz == WeightZone.RED ? BAD : wz == WeightZone.YELLOW ? WARN : MUTED;
            String wt = String.format("%.1f kg", d.weight);
            g.drawString(font, wt, x + w - 6 - font.width(wt), y + 10, alpha(wc, a), false);
        }

        int sx = x, sy = corner.top() ? y + h + 1 : y - 14;
        for (StatusList.Entry e : statuses) {
            String t = e.seconds() >= 0 ? fmt(e.seconds()) : null;
            int cw = 14 + (t != null ? font.width(t) + 3 : 0);
            panel(g, sx, sy, sx + cw, sy + 13, 0xC0101317, 0x30FFFFFF);
            icon(g, e.icon(), sx + 2, sy + 2, e.color());
            if (t != null) g.drawString(font, t, sx + 14, sy + 3, 0xFFD0D0D0, false);
            sx += cw + 2;
        }
        g.pose().popMatrix();
    }

    private static void row(GuiGraphics g, Font font, int x, int y, String key, float frac, int value, int color, float a, int right) {
        g.drawString(font, Component.translatable("hud.shealthsystem." + key), x, y, alpha(MUTED, a), false);
        String v = String.valueOf(value);
        int barX = x + 30, barEnd = right - 18;
        bar(g, barX, y + 3, barEnd - barX, 3, frac, color, a);
        g.drawString(font, v, right - font.width(v), y, alpha(TEXT, a), false);
    }

    private static void renderTreatment(GuiGraphics g, Font font, HealthData d, Minecraft mc) {
        if (d.treatTicks <= 0 || d.treatTotal <= 0 || d.treatPart < 0) return;
        int w = 160, cx = g.guiWidth() / 2, y = g.guiHeight() - 62;
        ItemStack stack = d.treatPart >= 0 ? findTreatStack(mc) : ItemStack.EMPTY;
        Component label = ClientFx.extracting || stack.is(net.minecraft.world.item.Items.ARROW)
                ? Component.translatable("hud.shealthsystem.extracting", Component.translatable("part.shealthsystem." + BodyPart.VALUES[d.treatPart].id))
                : Component.translatable("hud.shealthsystem.applying",
                stack.isEmpty() ? Component.literal("?") : stack.getHoverName(),
                Component.translatable("part.shealthsystem." + BodyPart.VALUES[d.treatPart].id));
        boolean arrow = d.treatSlot == com.scypter.shealthsystem.event.SurvivalHandler.ARROW_SLOT;

        int top = g.guiHeight() - 59 - 34 - (arrow ? 6 : 0), x0 = cx - w / 2, x1 = cx + w / 2;
        panel(g, x0, top, x1, top + (arrow ? 30 : 24), 0xD0101317, 0x30FFFFFF);
        g.drawCenteredString(font, label, cx, top + 5, TEXT);
        bar(g, x0 + 6, top + 17, w - 12, 3, 1f - d.treatTicks / (float) d.treatTotal, ACCENT, 1f);
        if (arrow) {
            float k = Math.min(1f, d.tension / 100f);
            int col = lerpColor(lerpColor(0xFF6FC96A, 0xFFE0A030, Math.min(1f, k * 2f)), 0xFFE5534B, Math.max(0f, k * 2f - 1f));
            if (k > 0.75f) col = lerpColor(col, 0xFFFFFFFF, 0.25f * (0.5f + 0.5f * Mth.sin(System.currentTimeMillis() / 70f)));
            bar(g, x0 + 6, top + 23, w - 12, 3, k, col, 1f);
        }
    }

    private static int lerpColor(int a, int b, float t) {
        int r = (int) Mth.lerp(t, a >> 16 & 255, b >> 16 & 255), gg = (int) Mth.lerp(t, a >> 8 & 255, b >> 8 & 255), bb = (int) Mth.lerp(t, a & 255, b & 255);
        return 0xFF000000 | r << 16 | gg << 8 | bb;
    }

    private static ItemStack findTreatStack(Minecraft mc) {
        return HealthScreen.lastTreatStack;
    }

    static String fmt(int s) {
        return s >= 60 ? (s / 60) + ":" + String.format("%02d", s % 60) : s + "s";
    }

    private HealthHud() {}
}
