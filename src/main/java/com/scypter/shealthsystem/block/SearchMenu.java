package com.scypter.shealthsystem.block;

import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.registry.ModAttachments;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class SearchMenu extends ChestMenu {
    private final RemainsBlockEntity be;
    private final Player player;
    private int timer;

    public SearchMenu(int id, Inventory inv, RemainsBlockEntity be) {
        super(MenuType.GENERIC_9x6, id, inv, be, 6);
        this.be = be;
        this.player = inv.player;
        for (int i = 0; i < RemainsBlockEntity.SIZE; i++) {
            Slot old = slots.get(i);
            Slot s = new Slot(be, i, old.x, old.y) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player p) { return !be.hidden(getContainerSlot()); }
            };
            s.index = i;
            slots.set(i, s);
        }
    }

    private int searchDelay() {
        HealthData d = ModAttachments.get(player);
        int t = 14;
        if (!d.painSuppressed() && (d.armImpaired(BodyPart.LEFT_ARM) || d.armImpaired(BodyPart.RIGHT_ARM))) t += 8;
        if (d.concussionTicks > 0) t += 6;
        return t;
    }

    @Override
    public void broadcastChanges() {
        if (player.level() instanceof ServerLevel level && be.nextHidden() >= 0 && ++timer >= searchDelay()) {
            timer = 0;
            int next = be.nextHidden();
            be.reveal(next);
            be.setChanged();
            level.playSound(null, be.getBlockPos(), SoundEvents.BUNDLE_REMOVE_ONE, SoundSource.BLOCKS, 0.6f, 0.8f + level.random.nextFloat() * 0.3f);
        } else if (be.nextHidden() < 0 && be.revealed != RemainsBlockEntity.ALL) {
            be.revealed = RemainsBlockEntity.ALL;
            be.setChanged();
        }
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player p) {
        return !be.isRemoved() && be.stillValid(p);
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        if (be.getLevel() instanceof ServerLevel level && be.isEmpty() && !be.isRemoved()) {
            level.removeBlock(be.getBlockPos(), false);
        }
    }
}
