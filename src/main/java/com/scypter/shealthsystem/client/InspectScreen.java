package com.scypter.shealthsystem.client;

import com.scypter.shealthsystem.body.BloodType;
import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.network.InspectPayload;
import com.scypter.shealthsystem.event.Aid;
import com.scypter.shealthsystem.item.MedicalItem;
import com.scypter.shealthsystem.network.AidPayload;
import com.scypter.shealthsystem.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

import static com.scypter.shealthsystem.client.UiKit.*;

public class InspectScreen extends Screen {
    private static final int H = 246, SLOT = 20, COLS = 5;
    private final int W;
    private final boolean aid;
    private final List<Integer> medSlots = new ArrayList<>();
    private InspectPayload p;
    private int selected = -1;
    private int left, top;
    private float fit = 1f;

    public InspectScreen(InspectPayload p) {
        super(Component.translatable("screen.shealthsystem.inspect", p.name()));
        this.p = p;
        this.aid = Minecraft.getInstance().player.getId() != p.entity();
        this.W = aid ? 424 : 300;
    }

    public static void open(InspectPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (!p.refresh()) mc.setScreen(new InspectScreen(p));
        else if (mc.screen instanceof InspectScreen s && s.p.entity() == p.entity()) s.p = p;
    }

    @Override protected void init() {
        fit = UiKit.fit(width, height, W, H);
        left = Math.round((width / fit - W) / 2);
        top = Math.round((height / fit - H) / 2);
    }
    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void tick() {
        if (!aid) return;
        var target = minecraft.level.getEntity(p.entity());
        if (target == null || !target.isAlive() || target.distanceToSqr(minecraft.player) > 16) onClose();
    }

    @Override
    public void removed() {
        if (aid) ClientPacketDistributor.sendToServer(new AidPayload(Aid.CLOSE, 0));
    }

    private MedicalItem selectedMed() {
        return selected >= 0 && minecraft.player.getInventory().getItem(selected).getItem() instanceof MedicalItem m ? m : null;
    }

    private int medX() { return left + 304; }
    private int slotX(int k) { return medX() + (k % COLS) * (SLOT + 2); }
    private int slotY(int k) { return top + 40 + (k / COLS) * (SLOT + 2); }
    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    private BodyPart partAt(double mx, double my) {
        for (BodyPart part : BodyPart.VALUES) if (in(mx, my, left + 106, top + 26 + part.ordinal() * 12, 184, 12)) return part;
        return BodyRenderer.hit(mx, my, left + 14, top + 30, 1.45f);
    }

    private void treat(int slot, BodyPart part) {
        HealthScreen.lastTreatStack = slot == Aid.ARROW_SLOT ? new ItemStack(Items.ARROW) : minecraft.player.getInventory().getItem(slot).copy();
        ClientPacketDistributor.sendToServer(new AidPayload(slot, part.ordinal()));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        if (!aid) return super.mouseClicked(e, doubleClick);
        HealthData d = p.data();
        double mx = e.x() / fit, my = e.y() / fit;
        if (treating() && in(mx, my, left + W - 54, top + H - 20, 46, 16)) {
            ClientPacketDistributor.sendToServer(new AidPayload(Aid.CANCEL, 0));
            return true;
        }
        for (int k = 0; k < medSlots.size(); k++) if (in(mx, my, slotX(k), slotY(k), SLOT, SLOT)) {
            int slot = medSlots.get(k);
            selected = selected == slot ? -1 : slot;
            MedicalItem med = selectedMed();
            if (med != null && !med.kind.targeted()) {
                if (Aid.canAid(med, d, BodyPart.THORAX)) treat(slot, BodyPart.THORAX);
                selected = -1;
            }
            return true;
        }
        BodyPart part = partAt(mx, my);
        if (part == null) { selected = -1; return super.mouseClicked(e, doubleClick); }
        MedicalItem med = selectedMed();
        if (med != null) {
            if (Aid.canAid(med, d, part)) { treat(selected, part); selected = -1; }
        } else if (d.arrows[part.ordinal()] > 0) treat(Aid.ARROW_SLOT, part);
        else for (int slot : medSlots) {
            var m = (MedicalItem) minecraft.player.getInventory().getItem(slot).getItem();
            if (m.kind.targeted() && Aid.canAid(m, d, part)) { treat(slot, part); break; }
        }
        return true;
    }

    private boolean treating() {
        HealthData own = minecraft.player.getData(ModAttachments.HEALTH);
        return own.treatTicks > 0 && own.treatTotal > 0 && own.treatPart >= 0;
    }

    private void renderAid(GuiGraphics g, int mx, int my) {
        HealthData d = p.data();
        var inv = minecraft.player.getInventory();
        g.drawString(font, Component.translatable("screen.shealthsystem.medicine"), medX(), top + 28, MUTED, false);
        int cells = Math.max(10, (medSlots.size() + COLS - 1) / COLS * COLS);
        for (int k = 0; k < cells; k++) {
            boolean has = k < medSlots.size();
            boolean usable = has && usable((MedicalItem) inv.getItem(medSlots.get(k)).getItem(), d);
            boolean hov = has && in(mx, my, slotX(k), slotY(k), SLOT, SLOT);
            panel(g, slotX(k), slotY(k), slotX(k) + SLOT, slotY(k) + SLOT, hov ? 0xFF2E353F : PANEL, has && medSlots.get(k) == selected ? ACCENT : usable ? GOOD : LINE);
            if (!has) continue;
            ItemStack st = inv.getItem(medSlots.get(k));
            g.renderItem(st, slotX(k) + 2, slotY(k) + 2);
            g.renderItemDecorations(font, st, slotX(k) + 2, slotY(k) + 2);
            if (hov) g.setTooltipForNextFrame(font, st, Math.round(mx * fit), Math.round(my * fit));
        }
        if (medSlots.isEmpty()) g.drawString(font, Component.translatable("screen.shealthsystem.no_meds"), medX(), top + 90, MUTED, false);

        int fy = top + H - 20;
        rect(g, left + 1, fy - 3, left + W - 1, fy - 2, LINE);
        if (!treating()) {
            g.drawString(font, Component.translatable("screen.shealthsystem.aid_hint"), left + 10, fy + 4, MUTED, false);
            return;
        }
        HealthData own = minecraft.player.getData(ModAttachments.HEALTH);
        g.drawString(font, Component.translatable("hud.shealthsystem.applying", HealthScreen.lastTreatStack.getHoverName(),
                Component.translatable("part.shealthsystem." + BodyPart.VALUES[own.treatPart].id)), left + 10, fy + 1, TEXT, false);
        bar(g, left + 10, fy + 12, W - 74, 3, 1f - own.treatTicks / (float) own.treatTotal, ACCENT, 1f);
        panel(g, left + W - 54, fy, left + W - 8, fy + 16, in(mx, my, left + W - 54, fy, 46, 16) ? 0xFF4A2A2A : PANEL, BAD);
        g.drawCenteredString(font, Component.translatable("screen.shealthsystem.cancel"), left + W - 31, fy + 4, TEXT);
    }

    private static boolean usable(MedicalItem med, HealthData d) {
        for (BodyPart part : BodyPart.VALUES) if (Aid.canAid(med, d, part)) return true;
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int mx = Math.round(mouseX / fit), my = Math.round(mouseY / fit);
        g.pose().pushMatrix();
        g.pose().scale(fit, fit);
        HealthData d = p.data();
        panel(g, left, top, left + W, top + H, BG, LINE);
        rect(g, left + 1, top + 1, left + W - 1, top + 20, PANEL_2);
        g.drawString(font, title, left + 10, top + 6, ACCENT, false);
        Component mode = Component.translatable(p.detailed() ? "screen.shealthsystem.inspect_detailed" : "screen.shealthsystem.inspect_visual");
        g.drawString(font, mode, left + W - 10 - font.width(mode), top + 6, MUTED, false);

        BodyPart hover = null;
        boolean[] mask = null;
        if (aid) {
            medSlots.clear();
            var inv = minecraft.player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).getItem() instanceof MedicalItem) medSlots.add(i);
            if (selectedMed() == null) selected = -1;
            hover = partAt(mx, my);
            MedicalItem med = selectedMed();
            if (med != null) {
                mask = new boolean[BodyPart.VALUES.length];
                for (BodyPart part : BodyPart.VALUES) mask[part.ordinal()] = Aid.canAid(med, d, part);
            }
        }
        BodyRenderer.draw(g, d, left + 14, top + 30, 1.45f, 1f, hover, mask, System.currentTimeMillis());

        int x = left + 110, y = top + 28;
        for (BodyPart part : BodyPart.VALUES) {
            int i = part.ordinal();
            float f = d.frac(part);
            if (part == hover) round(g, x - 4, y - 2, x + 180, y + 10, 0xFF2A3038);
            if (mask != null && mask[i]) outline(g, x - 4, y - 2, x + 180, y + 10, GOOD);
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
            if (d.dirtyDressing(i)) icon(g, StatusList.BLEED, ix -= 11, y - 1, 0xFFA88A50);
            if (d.freshWound[i] > 0) icon(g, StatusList.TOURNIQUET, ix -= 11, y - 1, 0xFFF0A040);
            y += 12;
        }

        y += 6;
        rect(g, x, y, x + 180, y + 1, LINE);
        y += 6;
        for (Component line : findings(d)) {
            for (var row : font.split(line, 182)) {
                g.drawString(font, row, x, y, TEXT, false);
                y += 11;
            }
        }
        if (d.inComa()) g.drawString(font, Component.translatable("hud.shealthsystem.coma_time", d.comaTicks / 20), x, y, BAD, false);
        if (aid) renderAid(g, mx, my);
        g.pose().popMatrix();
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
