package com.scypter.shealthsystem.registry;

import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.block.RemainsBlock;
import com.scypter.shealthsystem.block.RemainsBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SHealthSystem.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SHealthSystem.MODID);

    public static final DeferredBlock<RemainsBlock> REMAINS = BLOCKS.registerBlock("remains", RemainsBlock::new,
            () -> BlockBehaviour.Properties.of().strength(8f, 1200f).sound(SoundType.WOOL).noOcclusion().pushReaction(PushReaction.BLOCK).noLootTable());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RemainsBlockEntity>> REMAINS_BE = BLOCK_ENTITIES.register("remains",
            () -> new BlockEntityType<>(RemainsBlockEntity::new, REMAINS.get()));

    public static final DeferredBlock<net.minecraft.world.level.block.Block> MEDICAL_TABLE = BLOCKS.registerSimpleBlock("medical_table",
            () -> BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD).ignitedByLava());

    private ModBlocks() {}
}
