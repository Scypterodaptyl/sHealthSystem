package com.scypter.shealthsystem.registry;

import com.scypter.shealthsystem.SHealthSystem;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class ModTags {
    public static final TagKey<Item> WEAK_ARMOR = tag("armor/weak");
    public static final TagKey<Item> HOT_ARMOR = tag("armor/hot");
    public static final TagKey<Item> WARM_ARMOR = tag("armor/warm");

    public static final TagKey<Item> ARMOR_LIGHT = tag("weight/armor_light");
    public static final TagKey<Item> ARMOR_HEAVY = tag("weight/armor_heavy");
    public static final TagKey<Item> ARMOR_GOLDEN = tag("weight/armor_golden");
    public static final TagKey<Item> ARMOR_VERY_HEAVY = tag("weight/armor_very_heavy");
    public static final TagKey<Item> HEAVY_BLOCKS = tag("weight/heavy_blocks");
    public static final TagKey<Item> INGOTS = tag("weight/ingots");

    public static final TagKey<Item> BLUNT = tag("trauma/blunt");
    public static final TagKey<Item> SLASHING = tag("trauma/slashing");
    public static final TagKey<Item> PIERCING = tag("trauma/piercing");

    public static final TagKey<Item> PERISHABLE = tag("perishable");
    public static final TagKey<Item> AIR_FILTERS = tag("air_filters");

    private static TagKey<Item> tag(String name) { return TagKey.create(Registries.ITEM, SHealthSystem.id(name)); }

    private ModTags() {}
}
