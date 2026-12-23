package com.scypter.shealthsystem.block;

import com.scypter.shealthsystem.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class RemainsBlockEntity extends BlockEntity implements Container {
    public static final int SIZE = 54;
    private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);

    public long revealed;
    public static final long ALL = (1L << SIZE) - 1;
    public String owner = "";

    public RemainsBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.REMAINS_BE.get(), pos, state);
    }

    public boolean add(ItemStack s) {

        java.util.List<Integer> free = new java.util.ArrayList<>();
        for (int i = 0; i < SIZE; i++) if (items.get(i).isEmpty()) free.add(i);
        if (free.isEmpty()) return false;
        items.set(free.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(free.size())), s);
        setChanged();
        return true;
    }

    public Component title() {
        return owner.isEmpty() ? Component.translatable("container.shealthsystem.remains")
                : Component.translatable("container.shealthsystem.remains_of", owner);
    }

    public int nextHidden() {
        int n = 0, pick = -1;
        for (int i = 0; i < SIZE; i++)
            if (hidden(i) && !items.get(i).isEmpty() && java.util.concurrent.ThreadLocalRandom.current().nextInt(++n) == 0) pick = i;
        return pick;
    }

    public boolean hidden(int slot) { return (revealed >> slot & 1L) == 0; }
    public void reveal(int slot) { revealed |= 1L << slot; }

    @Override public int getContainerSize() { return SIZE; }
    @Override public boolean isEmpty() { for (ItemStack s : items) if (!s.isEmpty()) return false; return true; }
    @Override public ItemStack getItem(int slot) { return hidden(slot) ? ItemStack.EMPTY : items.get(slot); }

    @Override public ItemStack removeItem(int slot, int amount) {
        if (hidden(slot)) return ItemStack.EMPTY;
        ItemStack r = ContainerHelper.removeItem(items, slot, amount);
        if (!r.isEmpty()) setChanged();
        return r;
    }

    @Override public ItemStack removeItemNoUpdate(int slot) {
        if (hidden(slot)) return ItemStack.EMPTY;
        return ContainerHelper.takeItem(items, slot);
    }

    @Override public void setItem(int slot, ItemStack stack) {
        if (hidden(slot) && !stack.isEmpty()) return;
        items.set(slot, stack);
        setChanged();
    }

    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return false; }
    @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(this, player); }
    @Override public void clearContent() { items.clear(); }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) net.minecraft.world.Containers.dropContents(level, pos, items);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        ContainerHelper.saveAllItems(out, items);
        out.putLong("revealed_mask", revealed);
        out.putString("owner", owner);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        items.clear();
        ContainerHelper.loadAllItems(in, items);
        revealed = in.getLongOr("revealed_mask", 0L);
        owner = in.getStringOr("owner", "");
    }
}
