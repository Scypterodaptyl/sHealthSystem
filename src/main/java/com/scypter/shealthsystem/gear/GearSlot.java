package com.scypter.shealthsystem.gear;

import com.scypter.shealthsystem.registry.ModAttachments;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class GearSlot extends Slot {
    public static final int X = -19;
    private final Player player;
    private final int index;

    public GearSlot(Player player, int index, int y) {
        super(new SimpleContainer(1), 0, X, y);
        this.player = player;
        this.index = index;
    }

    public int gearIndex() { return index; }
    private Gear gear() { return player.getData(ModAttachments.GEAR); }

    @Override public ItemStack getItem() { return gear().get(index); }
    @Override public boolean hasItem() { return !getItem().isEmpty(); }
    @Override public void set(ItemStack s) { gear().items.set(index, s); setChanged(); }
    @Override public void setByPlayer(ItemStack s, ItemStack old) { set(s); }
    @Override public ItemStack remove(int n) {
        ItemStack cur = getItem();
        if (cur.isEmpty()) return ItemStack.EMPTY;
        ItemStack r = cur.split(n);
        setChanged();
        return r;
    }
    @Override public void setChanged() { if (!player.level().isClientSide()) player.syncData(ModAttachments.GEAR); }
    @Override public int getMaxStackSize() { return 1; }
    @Override public int getMaxStackSize(ItemStack s) { return 1; }
    @Override public boolean mayPlace(ItemStack s) { return Gear.fits(index, s); }
    @Override public boolean isActive() { return !player.isCreative(); }
    @Override public boolean isFake() { return false; }
}
