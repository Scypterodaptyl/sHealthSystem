package com.scypter.shealthsystem.client;

import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.event.Hardcore;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = SHealthSystem.MODID, value = Dist.CLIENT)
public final class HardcoreClient {
    private static final int GIVE_UP_TICKS = 40;
    private static int lastSelected;
    private static int giveUpTicks;

    @SubscribeEvent
    public static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, SHealthSystem.id("locked_hotbar"), HardcoreClient::renderHotbar);
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, SHealthSystem.id("search_ring"), HardcoreClient::renderSearch);
        event.registerAboveAll(SHealthSystem.id("coma_hint"), HardcoreClient::renderComa);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        var d = p.getData(com.scypter.shealthsystem.registry.ModAttachments.HEALTH);
        if (!p.isCreative() && !p.isSpectator())
            p.setForcedPose(d.inComa() || d.crawling() ? net.minecraft.world.entity.Pose.SWIMMING : null);
        giveUpTicks = d.inComa() && ModKeys.GIVE_UP.isDown() ? giveUpTicks + 1 : 0;
        if (giveUpTicks == GIVE_UP_TICKS)
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(com.scypter.shealthsystem.network.GiveUpPayload.INSTANCE);
        Inventory inv = p.getInventory();
        int sel = inv.getSelectedSlot();
        if (Hardcore.locked(p, sel)) {
            int limit = Hardcore.hotbarLimit(p);

            inv.setSelectedSlot(lastSelected == limit - 1 ? 0 : limit - 1);
        }
        lastSelected = inv.getSelectedSlot();
    }

    private static void renderHotbar(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        int x0 = g.guiWidth() / 2 - 91, y = g.guiHeight() - 22;
        for (int i = 0; i < 9; i++) {
            if (!Hardcore.locked(mc.player, i)) continue;
            int x = x0 + i * 20 + 1;
            g.fill(x + 2, y + 3, x + 18, y + 19, 0xC0101215);
            g.fill(x + 6, y + 10, x + 14, y + 12, 0x60FFFFFF);
        }
    }

    @SubscribeEvent
    public static void onContainerForeground(net.neoforged.neoforge.client.event.ContainerScreenEvent.Render.Foreground event) {
        AbstractContainerScreen<?> s = event.getContainerScreen();
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || p.isCreative()) return;
        GuiGraphics g = event.getGuiGraphics();
        for (Slot slot : s.getMenu().slots) {
            if (slot.container != p.getInventory() || !Hardcore.locked(p, slot.getContainerSlot())) continue;
            g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0xE0101215);
            g.fill(slot.x + 4, slot.y + 7, slot.x + 12, slot.y + 9, 0x50FFFFFF);
        }
    }

    @SubscribeEvent
    public static void onScreenBackground(ScreenEvent.Render.Background event) {
        if (!(event.getScreen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen s)) return;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || p.isCreative()) return;
        GuiGraphics g = event.getGuiGraphics();

        int l = s.getGuiLeft(), t = s.getGuiTop();
        int x0 = l - 26, x1 = l + 3, y0 = t, y1 = t + 48;
        g.fill(x0 + 1, y0, x1, y0 + 1, 0xFF000000);
        g.fill(x0, y0 + 1, x0 + 1, y1 - 1, 0xFF000000);
        g.fill(x0 + 1, y1 - 1, x1, y1, 0xFF000000);
        g.fill(x0 + 1, y0 + 1, x1, y1 - 1, 0xFFC6C6C6);
        g.fill(x0 + 1, y0 + 1, x1, y0 + 3, 0xFFFFFFFF);
        g.fill(x0 + 1, y0 + 1, x0 + 3, y1 - 1, 0xFFFFFFFF);
        g.fill(x0 + 3, y1 - 3, x1, y1 - 1, 0xFF555555);
        for (Slot slot : s.getMenu().slots) {
            if (!(slot instanceof com.scypter.shealthsystem.gear.GearSlot gs)) continue;
            int x = l + slot.x, y = t + slot.y;
            g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF8B8B8B);
            g.fill(x - 1, y - 1, x + 16, y, 0xFF373737);
            g.fill(x - 1, y - 1, x, y + 16, 0xFF373737);
            g.fill(x + 16, y, x + 17, y + 17, 0xFFFFFFFF);
            g.fill(x, y + 16, x + 17, y + 17, 0xFFFFFFFF);
            if (!slot.hasItem()) {
                ItemStack ghost = new ItemStack(gs.gearIndex() == com.scypter.shealthsystem.gear.Gear.RIG
                        ? com.scypter.shealthsystem.registry.ModItems.TACTICAL_RIG.get() : com.scypter.shealthsystem.registry.ModItems.BACKPACK.get());
                g.renderFakeItem(ghost, x, y);
                g.fill(x, y, x + 16, y + 16, 0xA08B8B8B);
            }
        }
    }

    private static void renderSearch(GuiGraphics g, DeltaTracker delta) {
        if (com.scypter.shealthsystem.client.ClientFx.searchTicks <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null) return;
        float prog = 1f - (com.scypter.shealthsystem.client.ClientFx.searchTicks - delta.getGameTimeDeltaPartialTick(false))
                / com.scypter.shealthsystem.client.ClientFx.searchMax;
        prog = Math.max(0f, Math.min(1f, prog));

        float cx = (g.guiWidth() - 15) / 2 + 7.5f, cy = (g.guiHeight() - 15) / 2 + 7.5f;
        int segs = 48, lit = Math.round(prog * segs);
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        for (int i = 0; i < segs; i++) {
            double a = -Math.PI / 2 + i * 2 * Math.PI / segs;
            int x = (int) Math.round(Math.cos(a) * 11), y = (int) Math.round(Math.sin(a) * 11);
            g.fill(x - 1, y - 1, x + 1, y + 1, i < lit ? 0xE0F2F2F2 : 0x50000000);
        }
        g.pose().popMatrix();
    }

    private static void renderComa(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isCreative() || mc.player.isSpectator()) return;
        var d = mc.player.getData(com.scypter.shealthsystem.registry.ModAttachments.HEALTH);
        if (!d.inComa()) return;
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2 - 48;
        g.drawCenteredString(mc.font, Component.translatable("hud.shealthsystem.coma_time", d.comaTicks / 20), x, y, 0xFFB8BEC6);
        g.drawCenteredString(mc.font, Component.translatable("hud.shealthsystem.give_up", ModKeys.GIVE_UP.getTranslatedKeyMessage()), x, y + 12, 0xFF8A9098);
        if (giveUpTicks > 0) UiKit.rect(g, x - 40, y + 25, x - 40 + 80 * Math.min(giveUpTicks, GIVE_UP_TICKS) / GIVE_UP_TICKS, y + 27, 0xFFB01818);
    }

    private HardcoreClient() {}
}
