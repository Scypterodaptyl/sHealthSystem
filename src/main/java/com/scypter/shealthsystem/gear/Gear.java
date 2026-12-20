package com.scypter.shealthsystem.gear;

import com.scypter.shealthsystem.registry.ModItems;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.common.util.ValueIOSerializable;

public final class Gear implements ValueIOSerializable {
    public static final int RIG = 0, BACKPACK = 1, SIZE = 2;
    public final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);

    public ItemStack get(int i) { return items.get(i); }
    public boolean hasRig() { return items.get(RIG).is(ModItems.TACTICAL_RIG.get()); }
    public boolean hasBackpack() { return items.get(BACKPACK).is(ModItems.BACKPACK.get()); }

    public static boolean fits(int slot, ItemStack s) {
        return slot == RIG ? s.is(ModItems.TACTICAL_RIG.get()) : s.is(ModItems.BACKPACK.get());
    }

    @Override
    public void serialize(ValueOutput out) { ContainerHelper.saveAllItems(out, items, true); }

    @Override
    public void deserialize(ValueInput in) {
        items.replaceAll(s -> ItemStack.EMPTY);
        ContainerHelper.loadAllItems(in, items);
    }

    public static final AttachmentSyncHandler<Gear> SYNC = new AttachmentSyncHandler<>() {
        @Override
        public void write(RegistryFriendlyByteBuf buf, Gear g, boolean initial) {
            for (ItemStack s : g.items) ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, s);
        }

        @Override
        public Gear read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf, Gear prev) {
            Gear g = prev != null ? prev : new Gear();
            for (int i = 0; i < SIZE; i++) g.items.set(i, ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
            return g;
        }
    };
}
