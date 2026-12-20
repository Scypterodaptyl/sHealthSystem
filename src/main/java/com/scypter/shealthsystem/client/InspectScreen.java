package com.scypter.shealthsystem.client;

import com.scypter.shealthsystem.body.BloodType;
import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.network.InspectPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

import static com.scypter.shealthsystem.client.UiKit.*;

public class InspectScreen extends Screen {
    private static final int W = 300, H = 210;
    private final InspectPayload p;
    private int left, top;

    public InspectScreen(InspectPayload p) {
        super(Component.translatable("screen.shealthsystem.inspect", p.name()));
        this.p = p;
    }

    public static void open(InspectPayload p) {
        Minecraft.getInstance().setScreen(new InspectScreen(p));
    }

    @Override protected void init() { left = (width - W) / 2; top = (height - H) / 2; }
    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        HealthData d = p.data();
        panel(g, left, top, left + W, top + H, BG, LINE);
        rect(g, left + 1, top + 1, left + W - 1, top + 20, PANEL_2);
        g.drawString(font, title, left + 10, top + 6, ACCENT, false);
        Component mode = Component.translatable(p.detailed() ? "screen.shealthsystem.inspect_detailed" : "screen.shealthsystem.inspect_visual");
        g.drawString(font, mode, left + W - 10 - font.width(mode), top + 6, MUTED, false);

        BodyRenderer.draw(g, d, left + 14, top + 30, 1.45f, 1f, null, null, System.currentTimeMillis());

        int x = left + 110, y = top + 28;
        for (BodyPart part : BodyPart.VALUES) {
            int i = part.ordinal();
            float f = d.frac(part);
            String state = p.detailed() ? Math.round(d.hp(part)) + "/" + Math.round(d.max(part))
                    : Component.translatable(d.blacked(part) ? "inspect.shealthsystem.destroyed" : f < 0.35f ? "inspect.shealthsystem.critical"
                    : f < 0.75f ? "inspect.shealthsystem.wounded" : "inspect.shealthsystem.ok").getString();
            g.drawString(font, Component.translatable("part.shealthsystem." + part.id), x, y, TEXT, false);
            g.drawString(font, state, x + 80, y, hpColor(f), false);
            int ix = x + 170;
            if (d.heavyBleed[i]) icon(g, StatusList.HEAVY_BLEED, ix -= 11, y - 1, 0xFFFF3B30);
            else if (d.lightBleed[i]) icon(g, StatusList.BLEED, ix -= 11, y - 1, 0xFFFF8A80);
            if (d.fracture[i]) icon(g, StatusList.FRACTURE, ix -= 11, y - 1, 0xFFFFFFFF);
            if (d.arrows[i] > 0) icon(g, StatusList.BLEED, ix -= 11, y - 1, 0xFFE8C080);
            if (d.freshWound[i] > 0) icon(g, StatusList.TOURNIQUET, ix -= 11, y - 1, 0xFFF0A040);
            y += 12;
        }

        y += 6;
        rect(g, x, y, left + W - 10, y + 1, LINE);
        y += 6;
        for (Component line : findings(d)) {
            g.drawString(font, line, x, y, TEXT, false);
            y += 11;
        }
    }

    private List<Component> findings(HealthData d) {
        List<Component> l = new ArrayList<>();

        String skin = d.blood < 35 ? "grey" : d.blood < 55 ? "pale" : d.blood < 75 ? "slightly_pale" : "normal";
        l.add(Component.translatable("inspect.shealthsystem.skin", Component.translatable("inspect.shealthsystem.skin." + skin)));

        String pupils = d.concussionTicks > 0 ? "unequal" : d.overdosed() ? "pinpoint" : d.zombieStage >= 2 ? "dilated" : d.painkillerTicks > 0 ? "small" : "normal";
        l.add(Component.translatable("inspect.shealthsystem.pupils", Component.translatable("inspect.shealthsystem.pupils." + pupils)));
        if (d.feverish()) l.add(Component.translatable("inspect.shealthsystem.feverish"));
        if (p.detailed()) {
            int bpm = Math.round(68 + (100 - d.blood) * 0.9f + d.stress * 0.3f + (d.shockTicks > 0 ? 30 : 0) + (d.overdosed() ? 35 : 0) + (d.stimTicks > 0 ? 25 : 0));
            float temp = 36.6f + (d.feverish() ? 2.1f : 0) + (d.zombieStage >= 3 ? 0.8f : 0);
            l.add(Component.translatable("inspect.shealthsystem.vitals", bpm, String.format("%.1f", temp), Math.round(d.blood)));
            l.add(Component.translatable("inspect.shealthsystem.blood_group", d.bloodKnown ? BloodType.name(d.bloodType) : "???"));
            if (d.toxicity > 25) l.add(Component.translatable("inspect.shealthsystem.intoxicated"));
            if (d.badAir) l.add(Component.translatable("inspect.shealthsystem.wheezing"));
        }
        return l;
    }
}
