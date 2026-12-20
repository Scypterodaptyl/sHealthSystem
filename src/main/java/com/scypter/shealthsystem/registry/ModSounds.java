package com.scypter.shealthsystem.registry;

import com.scypter.shealthsystem.SHealthSystem;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, SHealthSystem.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> BANDAGE = reg("med.bandage");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOURNIQUET = reg("med.tourniquet");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPLINT = reg("med.splint");
    public static final DeferredHolder<SoundEvent, SoundEvent> INJECTOR = reg("med.injector");
    public static final DeferredHolder<SoundEvent, SoundEvent> PILLS = reg("med.pills");
    public static final DeferredHolder<SoundEvent, SoundEvent> OINTMENT = reg("med.ointment");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDKIT_OPEN = reg("med.medkit_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDKIT_USE = reg("med.medkit_use");
    public static final DeferredHolder<SoundEvent, SoundEvent> SURGERY = reg("med.surgery");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRINK = reg("med.drink");
    public static final DeferredHolder<SoundEvent, SoundEvent> TREAT_DONE = reg("med.done");

    public static final DeferredHolder<SoundEvent, SoundEvent> GROAN = reg("body.groan");
    public static final DeferredHolder<SoundEvent, SoundEvent> COUGH = reg("body.cough");
    public static final DeferredHolder<SoundEvent, SoundEvent> BREATH = reg("body.breath");
    public static final DeferredHolder<SoundEvent, SoundEvent> PAIN = reg("body.pain");
    public static final DeferredHolder<SoundEvent, SoundEvent> BONE_BREAK = reg("body.bone_break");
    public static final DeferredHolder<SoundEvent, SoundEvent> HEARTBEAT = reg("body.heartbeat");
    public static final DeferredHolder<SoundEvent, SoundEvent> TINNITUS = reg("body.tinnitus");
    public static final DeferredHolder<SoundEvent, SoundEvent> HELMET_RICOCHET = reg("body.helmet_ricochet");

    private static DeferredHolder<SoundEvent, SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(SHealthSystem.id(name)));
    }

    private ModSounds() {}
}
