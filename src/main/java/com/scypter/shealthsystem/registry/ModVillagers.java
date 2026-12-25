package com.scypter.shealthsystem.registry;

import com.google.common.collect.ImmutableSet;
import com.scypter.shealthsystem.SHealthSystem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerTrades.EmeraldForItems;
import net.minecraft.world.entity.npc.villager.VillagerTrades.ItemsForEmeralds;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = SHealthSystem.MODID)
public final class ModVillagers {
    public static final DeferredRegister<PoiType> POI = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, SHealthSystem.MODID);
    public static final DeferredRegister<VillagerProfession> PROFESSIONS = DeferredRegister.create(Registries.VILLAGER_PROFESSION, SHealthSystem.MODID);

    public static final DeferredHolder<PoiType, PoiType> MEDIC_POI = POI.register("medic",
            () -> new PoiType(Set.copyOf(ModBlocks.MEDICAL_TABLE.get().getStateDefinition().getPossibleStates()), 1, 1));
    public static final DeferredHolder<VillagerProfession, VillagerProfession> MEDIC = PROFESSIONS.register("medic",
            () -> new VillagerProfession(Component.translatable("entity.shealthsystem.villager.medic"),
                    h -> h.is(MEDIC_POI.getKey()), h -> h.is(MEDIC_POI.getKey()), ImmutableSet.of(), ImmutableSet.of(), SoundEvents.VILLAGER_WORK_CLERIC));

    @SubscribeEvent
    public static void trades(VillagerTradesEvent event) {
        if (!event.getType().equals(MEDIC.getKey())) return;
        var t = event.getTrades();
        t.get(1).addAll(List.of(new EmeraldForItems(Items.PAPER, 24, 16, 2), new ItemsForEmeralds(ModItems.BANDAGE.get(), 1, 3, 2), new ItemsForEmeralds(ModItems.BOILED_WATER.get(), 1, 2, 2)));
        t.get(2).addAll(List.of(new EmeraldForItems(Items.GLASS_BOTTLE, 9, 12, 10), new ItemsForEmeralds(ModItems.TOURNIQUET.get(), 2, 1, 5),
                new ItemsForEmeralds(ModItems.SPLINT.get(), 2, 1, 5), new ItemsForEmeralds(ModItems.ANTISEPTIC.get(), 3, 1, 5)));
        t.get(3).addAll(List.of(new EmeraldForItems(Items.HONEY_BOTTLE, 3, 12, 20), new ItemsForEmeralds(ModItems.IBUPROFEN.get(), 3, 1, 10),
                new ItemsForEmeralds(ModItems.SALINE.get(), 4, 1, 10), new ItemsForEmeralds(ModItems.BLOOD_KIT.get(), 3, 1, 10)));
        t.get(4).addAll(List.of(new ItemsForEmeralds(ModItems.ANTIBIOTICS.get(), 8, 1, 6, 15), new ItemsForEmeralds(ModItems.BURN_GEL.get(), 4, 1, 15),
                new ItemsForEmeralds(ModItems.IFAK.get(), 14, 1, 3, 15)));
        t.get(5).addAll(List.of(new ItemsForEmeralds(ModItems.MORPHINE.get(), 10, 1, 4, 30), new ItemsForEmeralds(ModItems.SURGICAL_KIT.get(), 20, 1, 3, 30),
                new ItemsForEmeralds(ModItems.SCAR_OINTMENT.get(), 28, 1, 2, 30),
                new ItemsForEmeralds(ModItems.ANTIVIRAL.get(), 32, 1, 2, 30)));
    }

    private ModVillagers() {}
}
