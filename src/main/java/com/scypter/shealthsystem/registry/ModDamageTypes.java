package com.scypter.shealthsystem.registry;

import com.scypter.shealthsystem.SHealthSystem;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;

public final class ModDamageTypes {
    public static final ResourceKey<DamageType> FATAL_WOUND = ResourceKey.create(Registries.DAMAGE_TYPE, SHealthSystem.id("fatal_wound"));
    public static final ResourceKey<DamageType> LIMB_FAILURE = ResourceKey.create(Registries.DAMAGE_TYPE, SHealthSystem.id("limb_failure"));

    public static final ResourceKey<DamageType> ZOMBIE_VIRUS = ResourceKey.create(Registries.DAMAGE_TYPE, SHealthSystem.id("zombie_virus"));
    public static final ResourceKey<DamageType> BLOOD_LOSS = ResourceKey.create(Registries.DAMAGE_TYPE, SHealthSystem.id("blood_loss"));

    public static DamageSource source(Level level, ResourceKey<DamageType> key) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(key));
    }

    private ModDamageTypes() {}
}
