package com.scypter.shealthsystem.item;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

public class MedicalCaseItem extends Item {
    public static final int SIZE = 9;

    public MedicalCaseItem(Properties props) { super(props); }

    public static boolean medical(ItemStack s) {
        return s.getItem() instanceof MedicalItem || s.getItem() instanceof BloodItem;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) {
            ItemStack stack = player.getItemInHand(hand);
            int lockedSlot = hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : -1;
            sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new CaseMenu(id, inv, stack, lockedSlot), stack.getHoverName()));
            level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.7f, 1.3f);
        }
        return InteractionResult.SUCCESS;
    }

    static final class CaseMenu extends ChestMenu {
        private final ItemStack stack;
        private final SimpleContainer box;

        CaseMenu(int id, Inventory inv, ItemStack stack, int lockedHotbar) {
            this(id, inv, stack, lockedHotbar, load(stack));
        }

        private CaseMenu(int id, Inventory inv, ItemStack stack, int lockedHotbar, SimpleContainer box) {
            super(MenuType.GENERIC_9x1, id, inv, box, 1);
            this.stack = stack;
            this.box = box;
            box.addListener(c -> save());
            for (int i = 0; i < SIZE; i++) {
                Slot old = slots.get(i);
                Slot s = new Slot(box, i, old.x, old.y) {
                    @Override public boolean mayPlace(ItemStack it) { return medical(it); }
                };
                s.index = i;
                slots.set(i, s);
            }
            if (lockedHotbar >= 0) {
                int idx = SIZE + 27 + lockedHotbar;
                Slot old = slots.get(idx);
                Slot s = new Slot(inv, lockedHotbar, old.x, old.y) {
                    @Override public boolean mayPickup(Player p) { return false; }
                    @Override public boolean mayPlace(ItemStack it) { return false; }
                };
                s.index = idx;
                slots.set(idx, s);
            }
        }

        private static SimpleContainer load(ItemStack stack) {
            SimpleContainer c = new SimpleContainer(SIZE);
            NonNullList<ItemStack> l = NonNullList.withSize(SIZE, ItemStack.EMPTY);
            stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(l);
            for (int i = 0; i < SIZE; i++) c.setItem(i, l.get(i));
            return c;
        }

        private void save() {
            stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(box.getItems()));
        }

        @Override
        public void clicked(int slot, int button, net.minecraft.world.inventory.ClickType type, Player p) {

            if (type == net.minecraft.world.inventory.ClickType.SWAP && button == p.getInventory().getSelectedSlot()) return;
            super.clicked(slot, button, type, p);
        }

        @Override
        public boolean stillValid(Player p) {
            return !stack.isEmpty() && (p.getMainHandItem() == stack || p.getOffhandItem() == stack);
        }

        @Override
        public void removed(Player p) {
            super.removed(p);
            save();
        }
    }
}
