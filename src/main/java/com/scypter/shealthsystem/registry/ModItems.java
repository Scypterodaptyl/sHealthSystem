package com.scypter.shealthsystem.registry;

import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.item.MedicalItem;
import com.scypter.shealthsystem.item.MedicalItem.Kind;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SHealthSystem.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SHealthSystem.MODID);
    public static final List<DeferredItem<MedicalItem>> ALL = new ArrayList<>();

    public static final DeferredItem<MedicalItem> BANDAGE = med("bandage", Kind.BANDAGE, 16);
    public static final DeferredItem<MedicalItem> TOURNIQUET = med("tourniquet", Kind.TOURNIQUET, 8);
    public static final DeferredItem<MedicalItem> SPLINT = med("splint", Kind.SPLINT, 4);
    public static final DeferredItem<MedicalItem> MORPHINE = med("morphine", Kind.MORPHINE, 4);
    public static final DeferredItem<MedicalItem> IBUPROFEN = med("ibuprofen", Kind.IBUPROFEN, 8);
    public static final DeferredItem<MedicalItem> ANALGIN = med("analgin", Kind.ANALGIN, 8);
    public static final DeferredItem<MedicalItem> PAIN_BALM = med("pain_balm", Kind.BALM, 8);
    public static final DeferredItem<MedicalItem> SURGICAL_KIT = med("surgical_kit", Kind.SURGICAL, 1);
    public static final DeferredItem<MedicalItem> FIELD_SURGERY_KIT = med("field_surgery_kit", Kind.FIELD_SURGERY, 1);
    public static final DeferredItem<MedicalItem> ANTISEPTIC = med("antiseptic", Kind.ANTISEPTIC, 8);
    public static final DeferredItem<MedicalItem> HERBAL_TEA = med("herbal_tea", Kind.HERBAL_TEA, 16);
    public static final DeferredItem<MedicalItem> BOILED_WATER = med("boiled_water", Kind.BOILED_WATER, 16);

    public static final DeferredItem<MedicalItem> ANTIBIOTICS = med("antibiotics", Kind.ANTIBIOTICS, 8);
    public static final DeferredItem<MedicalItem> ADRENALINE = med("adrenaline", Kind.ADRENALINE, 4);
    public static final DeferredItem<Item> BLOOD_TEST = ITEMS.registerItem("blood_test_card", p -> new com.scypter.shealthsystem.item.DiagnosticItem(p, false), () -> new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> STETHOSCOPE = ITEMS.registerItem("stethoscope", p -> new com.scypter.shealthsystem.item.DiagnosticItem(p, true), () -> new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> CLOTH_MASK = ITEMS.registerItem("cloth_mask", Item::new, () -> new Item.Properties().stacksTo(1).durability(400)
            .component(net.minecraft.core.component.DataComponents.EQUIPPABLE, net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.HEAD).build()));
    public static final DeferredItem<Item> RESPIRATOR = ITEMS.registerItem("respirator", Item::new, () -> new Item.Properties().stacksTo(1).durability(1200)
            .component(net.minecraft.core.component.DataComponents.EQUIPPABLE, net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.HEAD).build()));
    public static final DeferredItem<MedicalItem> ANTIVIRAL = med("antiviral_injector", Kind.ANTIVIRAL, 2);
    public static final DeferredItem<MedicalItem> IV_BAG = med("iv_bag", Kind.IV_BAG, 4);
    public static final DeferredItem<MedicalItem> SALINE = med("saline", Kind.SALINE, 4);
    public static final DeferredItem<MedicalItem> BURN_GEL = med("burn_gel", Kind.BURN_GEL, 8);
    public static final DeferredItem<MedicalItem> SCAR_OINTMENT = med("scar_ointment", Kind.SCAR_OINTMENT, 4);
    public static final DeferredItem<Item> DEFIBRILLATOR = ITEMS.registerItem("defibrillator", Item::new, () -> new Item.Properties().stacksTo(1).durability(12));
    public static final DeferredItem<Item> MEDICAL_CASE = ITEMS.registerItem("medical_case", com.scypter.shealthsystem.item.MedicalCaseItem::new, () -> new Item.Properties().stacksTo(1)
            .component(net.minecraft.core.component.DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.EMPTY));
    public static final DeferredItem<Item> TACTICAL_RIG = ITEMS.registerItem("tactical_rig", Item::new, () -> new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> BACKPACK = ITEMS.registerItem("backpack", Item::new, () -> new Item.Properties().stacksTo(1));

    public static final DeferredItem<net.minecraft.world.item.BlockItem> MEDICAL_TABLE = ITEMS.registerSimpleBlockItem(ModBlocks.MEDICAL_TABLE);

    public static final DeferredItem<com.scypter.shealthsystem.item.BloodItem> BLOOD_KIT = ITEMS.registerItem("blood_collection_kit",
            p -> new com.scypter.shealthsystem.item.BloodItem(p, false), () -> new Item.Properties().stacksTo(8));
    public static final DeferredItem<com.scypter.shealthsystem.item.BloodItem> BLOOD_BAG = ITEMS.registerItem("blood_bag",
            p -> new com.scypter.shealthsystem.item.BloodItem(p, true), () -> new Item.Properties().stacksTo(1));

    public static final DeferredItem<MedicalItem> POCKET_MEDKIT = kit("pocket_medkit", Kind.POCKET);
    public static final DeferredItem<MedicalItem> CAR_KIT = kit("car_kit", Kind.CAR);
    public static final DeferredItem<MedicalItem> IFAK = kit("ifak", Kind.IFAK);
    public static final DeferredItem<MedicalItem> FIELD_MEDKIT = kit("field_medkit", Kind.FIELD);
    public static final DeferredItem<MedicalItem> TRAUMA_BAG = kit("trauma_bag", Kind.TRAUMA);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.shealthsystem"))
            .icon(() -> new ItemStack(BANDAGE.get()))
            .displayItems((params, out) -> { ALL.forEach(i -> out.accept(i.get())); out.accept(BLOOD_KIT.get()); out.accept(BLOOD_TEST.get()); out.accept(STETHOSCOPE.get()); out.accept(CLOTH_MASK.get()); out.accept(RESPIRATOR.get());
                out.accept(DEFIBRILLATOR.get()); out.accept(MEDICAL_CASE.get()); out.accept(TACTICAL_RIG.get()); out.accept(BACKPACK.get()); out.accept(MEDICAL_TABLE.get()); })
            .build());

    private static DeferredItem<MedicalItem> med(String name, Kind kind, int stack) {
        DeferredItem<MedicalItem> item = ITEMS.registerItem(name, p -> new MedicalItem(p, kind), () -> new Item.Properties().stacksTo(stack));
        ALL.add(item);
        return item;
    }

    private static DeferredItem<MedicalItem> kit(String name, Kind kind) {
        DeferredItem<MedicalItem> item = ITEMS.registerItem(name, p -> new MedicalItem(p, kind), () -> new Item.Properties().durability(kind.resource));
        ALL.add(item);
        return item;
    }

    private ModItems() {}
}
