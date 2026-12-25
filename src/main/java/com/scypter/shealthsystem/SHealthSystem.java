package com.scypter.shealthsystem;

import com.scypter.shealthsystem.registry.ModAttachments;
import com.scypter.shealthsystem.registry.ModItems;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

@Mod(SHealthSystem.MODID)
public class SHealthSystem {
    public static final String MODID = "shealthsystem";

    public SHealthSystem(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        com.scypter.shealthsystem.registry.ModVillagers.POI.register(modBus);
        com.scypter.shealthsystem.registry.ModVillagers.PROFESSIONS.register(modBus);
        ModAttachments.REGISTER.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModItems.TABS.register(modBus);
        com.scypter.shealthsystem.registry.ModSounds.SOUNDS.register(modBus);
        com.scypter.shealthsystem.registry.ModComponents.REGISTER.register(modBus);
        com.scypter.shealthsystem.registry.ModBlocks.BLOCKS.register(modBus);
        com.scypter.shealthsystem.registry.ModBlocks.BLOCK_ENTITIES.register(modBus);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
