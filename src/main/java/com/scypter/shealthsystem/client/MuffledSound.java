package com.scypter.shealthsystem.client;

import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

public record MuffledSound(SoundInstance inner, float mul) implements SoundInstance {
    @Override public Identifier getIdentifier() { return inner.getIdentifier(); }
    @Override public @Nullable WeighedSoundEvents resolve(SoundManager m) { return inner.resolve(m); }
    @Override public @Nullable Sound getSound() { return inner.getSound(); }
    @Override public SoundSource getSource() { return inner.getSource(); }
    @Override public boolean isLooping() { return inner.isLooping(); }
    @Override public boolean isRelative() { return inner.isRelative(); }
    @Override public int getDelay() { return inner.getDelay(); }
    @Override public float getVolume() { return inner.getVolume() * mul; }
    @Override public float getPitch() { return inner.getPitch(); }
    @Override public double getX() { return inner.getX(); }
    @Override public double getY() { return inner.getY(); }
    @Override public double getZ() { return inner.getZ(); }
    @Override public Attenuation getAttenuation() { return inner.getAttenuation(); }
    @Override public boolean canStartSilent() { return inner.canStartSilent(); }
    @Override public boolean canPlaySound() { return inner.canPlaySound(); }
}
