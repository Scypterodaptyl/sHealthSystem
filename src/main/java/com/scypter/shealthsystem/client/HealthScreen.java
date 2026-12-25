package com.scypter.shealthsystem.client;

import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.body.WeightZone;
import com.scypter.shealthsystem.item.MedicalItem;
import com.scypter.shealthsystem.network.TreatPayload;
import com.scypter.shealthsystem.registry.ModAttachments;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

import static com.scypter.shealthsystem.client.UiKit.*;

public class HealthScreen extends Screen {
    static ItemStack lastTreatStack = ItemStack.EMPTY;

    private static final int W = 424, H = 270;
    private static final float DOLL_SCALE = 1.75f;
    private static final int SLOT = 20, MED_COLS = 5;

    private int left, top;
    private float fit = 1f;
    private int selectedSlot = -1;
    private BodyPart hoverPart;
    private final List<Integer> medSlots = new ArrayList<>();

    public HealthScreen() {
        super(Component.translatable("screen.shealthsystem.health"));
    }

    @Override
    protected void init() {
        fit = UiKit.fit(width, height, W, H);
        left = Math.round((width / fit - W) / 2);
        top = Math.round((height / fit - H) / 2);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private HealthData data() {
        return minecraft.player.getData(ModAttachments.HEALTH);
    }

    private void collectMeds() {
        medSlots.clear();
        Inventory inv = minecraft.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).getItem() instanceof MedicalItem) medSlots.add(i);
        if (selectedSlot >= 0 && !medSlots.contains(selectedSlot)) selectedSlot = -1;
    }

    private MedicalItem selectedMed() {
        if (selectedSlot < 0) return null;
        return minecraft.player.getInventory().getItem(selectedSlot).getItem() instanceof MedicalItem m ? m : null;
    }

    private static final int ROW_W = 142;
    private int dollX() { return left + 12; }
    private int dollY() { return top + 32; }
    private int listX() { return left + 126; }
    private int medX() { return left + 282; }
    private int medY() { return top + 40; }
    private int rowY(BodyPart p) { return top + 28 + p.ordinal() * 19; }
    private int medRows() { return Math.max(2, (medSlots.size() + MED_COLS - 1) / MED_COLS); }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int mx = Math.round(mouseX / fit), my = Math.round(mouseY / fit);
        g.pose().pushMatrix();
        g.pose().scale(fit, fit);
        collectMeds();
        HealthData d = data();
        long now = System.currentTimeMillis();
        int food = minecraft.player.getFoodData().getFoodLevel();

        panel(g, left, top, left + W, top + H, BG, LINE);
        rect(g, left + 1, top + 1, left + W - 1, top + 20, PANEL_2);
        rect(g, left + 1, top + 20, left + W - 1, top + 21, LINE);
        g.drawString(font, title, left + 10, top + 6, ACCENT, false);
        String totalStr = Math.round(d.totalHp()) + " / " + Math.round(d.totalMax());
        int tc = hpColor(d.totalHp() / d.totalMax());
        g.drawString(font, totalStr, left + W - 10 - font.width(totalStr), top + 6, tc, false);
        icon(g, StatusList.BLEED, left + W - 24 - font.width(totalStr), top + 5, tc);

        MedicalItem med = selectedMed();
        boolean[] mask = null;
        if (med != null) {
            mask = new boolean[BodyPart.VALUES.length];
            for (BodyPart p : BodyPart.VALUES) mask[p.ordinal()] = med.canTreat(d, p);
        }

        hoverPart = BodyRenderer.hit(mx, my, dollX(), dollY(), DOLL_SCALE);
        BodyPart rowHover = null;
        for (BodyPart p : BodyPart.VALUES)
            if (mx >= listX() && mx < listX() + ROW_W && my >= rowY(p) && my < rowY(p) + 18) rowHover = p;
        if (hoverPart == null) hoverPart = rowHover;
        BodyPart treating = d.treatPart >= 0 ? BodyPart.VALUES[d.treatPart] : null;
        BodyRenderer.draw(g, d, dollX(), dollY(), DOLL_SCALE, 1f, hoverPart != null ? hoverPart : treating, mask, now);

        for (BodyPart p : BodyPart.VALUES) {
            int x = listX(), y = rowY(p), i = p.ordinal(), x2 = x + ROW_W;
            boolean hl = p == hoverPart;
            round(g, x, y, x2, y + 18, hl ? 0xFF2A3038 : PANEL);
            if (mask != null && mask[i]) outline(g, x, y, x2, y + 18, alpha(GOOD, 0.6f + 0.4f * (float) Math.sin(now / 180.0)));
            g.drawString(font, Component.translatable("part.shealthsystem." + p.id), x + 4, y + 2, d.blacked(p) ? BAD : TEXT, false);
            String hp = d.blacked(p) ? "0" : String.valueOf(Math.round(d.hp(p)));
            String mxs = "/" + Math.round(d.max(p));
            int numW = font.width(hp) + font.width(mxs);
            g.drawString(font, mxs, x2 - 4 - font.width(mxs), y + 2, MUTED, false);
            g.drawString(font, hp, x2 - 4 - numW, y + 2, hpColor(d.frac(p)), false);
            int ix = x2 - 4 - numW - 3;
            if (d.heavyBleed[i]) icon(g, StatusList.HEAVY_BLEED, ix -= 11, y + 1, 0xFFFF3B30);
            else if (d.lightBleed[i]) icon(g, StatusList.BLEED, ix -= 11, y + 1, 0xFFFF8A80);
            if (d.fracture[i]) icon(g, StatusList.FRACTURE, ix -= 11, y + 1, 0xFFFFFFFF);
            if (d.freshWound[i] > 0) icon(g, StatusList.TOURNIQUET, ix -= 11, y + 1, 0xFFF0A040);
            if (d.dirtyDressing(i)) icon(g, StatusList.BLEED, ix -= 11, y + 1, 0xFFA88A50);
            if (d.burn[i]) icon(g, StatusList.FEVER, ix -= 11, y + 1, 0xFFFF9030);
            if (d.arrows[i] > 0) icon(g, StatusList.BLEED, ix -= 11, y + 1, 0xFFE8C080);
            bar(g, x + 4, y + 13, ROW_W - 8, 2, d.frac(p), hpColor(d.frac(p)), 1f);
        }

        int vx = listX(), vy = top + 28 + 7 * 19 + 6;
        vital(g, vx, vy, StatusList.THIRST, "hydration", d.hydration / 100f, String.valueOf(Math.round(d.hydration)), d.hydration < 25 ? BAD : 0xFF5DB8E8);
        vital(g, vx, vy + 13, StatusList.HUNGER, "energy", food / 20f, String.valueOf(food * 5), food <= 6 ? BAD : 0xFFE0A050);
        vital(g, vx, vy + 26, StatusList.EXHAUSTED, "stamina_legs", d.legStamina / 100f, String.valueOf(Math.round(d.legStamina)), d.legsExhausted ? BAD : 0xFFE6D06A);
        vital(g, vx, vy + 39, StatusList.PAINKILLER, "stamina_arms", d.armStamina / 100f, String.valueOf(Math.round(d.armStamina)), 0xFF8AB4F8);
        WeightZone wz = d.weightZone();
        int wc = wz == WeightZone.RED ? BAD : wz == WeightZone.YELLOW ? WARN : GOOD;
        vital(g, vx, vy + 52, StatusList.STRESS, "weight", d.weight / WeightZone.RED_KG, String.format("%.1f", d.weight), wc);
        int tick = VBAR_X + Math.round(VBAR_W * WeightZone.YELLOW_KG / WeightZone.RED_KG);
        rect(g, vx + tick, vy + 52 + 2, vx + tick + 1, vy + 52 + 8, WARN);
        vital(g, vx, vy + 65, StatusList.HEAVY_BLEED, "blood", d.blood / 100f,
                (d.bloodKnown ? com.scypter.shealthsystem.body.BloodType.name(d.bloodType) : "???"), d.blood < 45 ? BAD : d.blood < 70 ? WARN : 0xFFD04848);

        g.drawString(font, Component.translatable("screen.shealthsystem.medicine"), medX(), top + 28, MUTED, false);
        ItemStack hoverStack = ItemStack.EMPTY;
        int rows = medRows();
        for (int k = 0; k < rows * MED_COLS; k++) {
            int sx = medX() + (k % MED_COLS) * (SLOT + 2), sy = medY() + (k / MED_COLS) * (SLOT + 2);
            boolean has = k < medSlots.size();
            boolean sel = has && medSlots.get(k) == selectedSlot;
            boolean hov = has && mx >= sx && mx < sx + SLOT && my >= sy && my < sy + SLOT;
            panel(g, sx, sy, sx + SLOT, sy + SLOT, hov ? 0xFF2E353F : PANEL, sel ? ACCENT : LINE);
            if (has) {
                ItemStack st = minecraft.player.getInventory().getItem(medSlots.get(k));
                g.renderItem(st, sx + 2, sy + 2);
                g.renderItemDecorations(font, st, sx + 2, sy + 2);
                if (hov) hoverStack = st;
            }
        }
        int gridBottom = medY() + rows * (SLOT + 2);
        if (medSlots.isEmpty()) {
            int gw = MED_COLS * (SLOT + 2) - 2;
            rect(g, medX(), medY() + SLOT - 5, medX() + gw, medY() + SLOT + 7, 0xE0121519);
            g.drawCenteredString(font, Component.translatable("screen.shealthsystem.no_meds"), medX() + gw / 2, medY() + SLOT - 3, MUTED);
        }

        int ey = gridBottom + 18;
        g.drawString(font, Component.translatable("screen.shealthsystem.effects"), medX(), ey - 12, MUTED, false);
        List<StatusList.Entry> st = StatusList.collect(d, food);
        if (st.isEmpty()) g.drawString(font, Component.translatable("screen.shealthsystem.no_effects"), medX(), ey + 1, 0xFF5E656E, false);
        for (int k = 0; k < st.size() && ey + k * 12 < top + H - 34; k++) {
            var e = st.get(k);
            int y = ey + k * 12;
            icon(g, e.icon(), medX(), y, e.color());
            g.drawString(font, Component.translatable("effect.shealthsystem." + e.key()), medX() + 13, y + 1, TEXT, false);
            if (e.seconds() >= 0) {
                String t = HealthHud.fmt(e.seconds());
                g.drawString(font, t, left + W - 10 - font.width(t), y + 1, MUTED, false);
            }
        }

        int fy = top + H - 22;
        rect(g, left + 1, fy - 2, left + W - 1, fy - 1, LINE);
        if (d.treatTicks > 0 && d.treatTotal > 0 && treating != null) {
            Component lbl = Component.translatable("hud.shealthsystem.applying", lastTreatStack.isEmpty() ? Component.literal("?") : lastTreatStack.getHoverName(),
                    Component.translatable("part.shealthsystem." + treating.id));
            g.drawString(font, lbl, left + 10, fy + 2, TEXT, false);
            bar(g, left + 10, fy + 12, W - 60, 3, 1f - d.treatTicks / (float) d.treatTotal, ACCENT, 1f);
            boolean hovX = mx >= left + W - 44 && mx < left + W - 8 && my >= fy && my < fy + 16;
            panel(g, left + W - 44, fy, left + W - 8, fy + 16, hovX ? 0xFF4A2A2A : PANEL, BAD);
            g.drawCenteredString(font, Component.translatable("screen.shealthsystem.cancel"), left + W - 26, fy + 4, TEXT);
        }

        g.pose().popMatrix();
        if (!hoverStack.isEmpty()) g.setTooltipForNextFrame(font, hoverStack, mouseX, mouseY);
        else if (hoverPart != null) partTooltip(g, d, hoverPart, mouseX, mouseY);
    }

    private static final int VBAR_X = 64, VBAR_W = 50;

    private void vital(GuiGraphics g, int x, int y, int icon, String key, float frac, String value, int color) {
        icon(g, icon, x + 2, y, 0xFFB8BEC6);
        g.drawString(font, Component.translatable("screen.shealthsystem." + key), x + 15, y + 1, MUTED, false);
        bar(g, x + VBAR_X, y + 3, VBAR_W, 4, frac, color, 1f);
        g.drawString(font, value, x + ROW_W - 4 - font.width(value), y + 1, TEXT, false);
    }

    private void partTooltip(GuiGraphics g, HealthData d, BodyPart p, int mx, int my) {
        int i = p.ordinal();
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("part.shealthsystem." + p.id).withColor(ACCENT & 0xFFFFFF));
        lines.add(Component.literal(Math.round(d.hp(p)) + " / " + Math.round(d.max(p))).withColor(hpColor(d.frac(p)) & 0xFFFFFF));
        if (d.blacked(p)) lines.add(Component.translatable("effect.shealthsystem.destroyed").withColor(0xE5534B));
        if (d.heavyBleed[i]) lines.add(Component.translatable("effect.shealthsystem.heavy_bleed").withColor(0xFF3B30));
        if (d.lightBleed[i]) lines.add(Component.translatable("effect.shealthsystem.bleed").withColor(0xFF8A80));
        if (d.fracture[i]) lines.add(Component.translatable("effect.shealthsystem.fracture").withColor(0xFFFFFF));
        if (d.freshWound[i] > 0) lines.add(Component.translatable("effect.shealthsystem.fresh_wound").withColor(0xF0A040));
        if (d.burn[i]) lines.add(Component.translatable("effect.shealthsystem.burn").withColor(0xFF9030));
        if (d.arrows[i] > 0) lines.add(Component.translatable("effect.shealthsystem.arrow").append(d.arrows[i] > 1 ? " ×" + d.arrows[i] : "").withColor(0xE8C080));
        if (d.dressing[i] > 0) lines.add(Component.translatable(d.dirtyDressing(i) ? "effect.shealthsystem.dirty_bandage" : "effect.shealthsystem.bandaged").withColor(d.dirtyDressing(i) ? 0xA88A50 : 0xD8D8D0));
        if (d.scar[i] > 0) lines.add(Component.translatable("effect.shealthsystem.scar", d.scar[i], Math.round((d.fractureRisk(p) - 1f) * 100)).withColor(0xC8A0A0));
        if (d.scarHeal[i] > 0) lines.add(Component.translatable("effect.shealthsystem.scar_healing", HealthHud.fmt(d.scarHeal[i] / 20)).withColor(0x6FD08C));
        if (d.maxHp[i] < p.baseMax - 0.01f) lines.add(Component.translatable("effect.shealthsystem.operated").withColor(0x8FA4FF));
        g.setTooltipForNextFrame(font, lines, java.util.Optional.empty(), mx, my);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        double mx = e.x() / fit, my = e.y() / fit;
        HealthData d = data();

        int fy = top + H - 22;
        if (d.treatTicks > 0 && mx >= left + W - 44 && mx < left + W - 8 && my >= fy && my < fy + 16) {
            ClientPacketDistributor.sendToServer(new TreatPayload(-1, 0));
            return true;
        }

        for (int k = 0; k < medSlots.size(); k++) {
            int sx = medX() + (k % MED_COLS) * (SLOT + 2), sy = medY() + (k / MED_COLS) * (SLOT + 2);
            if (mx >= sx && mx < sx + SLOT && my >= sy && my < sy + SLOT) {
                int slot = medSlots.get(k);
                selectedSlot = selectedSlot == slot ? -1 : slot;
                MedicalItem med = selectedMed();

                if (med != null && !med.kind.targeted()) { treat(slot, BodyPart.THORAX); selectedSlot = -1; }
                return true;
            }
        }

        BodyPart p = hoverPart;
        if (p != null) {
            MedicalItem med = selectedMed();
            if (med != null) {
                if (med.canTreat(d, p)) treat(selectedSlot, p);
            } else {

                if (d.arrows[p.ordinal()] > 0) {
                    lastTreatStack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW);
                    ClientPacketDistributor.sendToServer(new TreatPayload(com.scypter.shealthsystem.event.SurvivalHandler.ARROW_SLOT, p.ordinal()));
                    return true;
                }
                for (int slot : medSlots) {
                    var m = (MedicalItem) minecraft.player.getInventory().getItem(slot).getItem();
                    if (m.kind.targeted() && m.canTreat(d, p)) { treat(slot, p); break; }
                }
            }
            return true;
        }
        selectedSlot = -1;
        return super.mouseClicked(e, doubleClick);
    }

    private void treat(int slot, BodyPart p) {
        lastTreatStack = minecraft.player.getInventory().getItem(slot).copy();
        ClientPacketDistributor.sendToServer(new TreatPayload(slot, p.ordinal()));
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (ModKeys.OPEN_HEALTH.matches(e)) { onClose(); return true; }
        return super.keyPressed(e);
    }
}
