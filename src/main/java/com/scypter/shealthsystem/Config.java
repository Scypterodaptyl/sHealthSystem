package com.scypter.shealthsystem;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    private static final ModConfigSpec.DoubleValue DAMAGE = mul("damageMultiplier", "All damage taken by body parts");
    private static final ModConfigSpec.DoubleValue THIRST = mul("thirstMultiplier", "Passive thirst rate");
    private static final ModConfigSpec.DoubleValue BLEEDING = mul("bleedingMultiplier", "Health and blood lost to bleeding");
    private static final ModConfigSpec.DoubleValue INFECTION = mul("infectionMultiplier", "Chance of wound infection and zombie virus");
    private static final ModConfigSpec.DoubleValue FRACTURE = mul("fractureMultiplier", "Chance of fractures");
    private static final ModConfigSpec.BooleanValue LOCK_SLOTS = flag("lockInventorySlots", "Lock inventory slots without a tactical rig and backpack");
    private static final ModConfigSpec.BooleanValue SPOILAGE = flag("foodSpoilage", "Cooked food spoils over time");
    private static final ModConfigSpec.BooleanValue CONTAINER_DELAY = flag("containerDelay", "Opening containers takes time");
    private static final ModConfigSpec.BooleanValue COMA = flag("coma", "Fall into a coma instead of dying at once");
    private static final ModConfigSpec.BooleanValue SCARS = flag("scars", "Coma and surgery leave scars that break more easily");
    private static final ModConfigSpec.BooleanValue DIRTY_BANDAGES = flag("dirtyBandages", "Bandages get dirty and have to be changed");
    private static final ModConfigSpec.BooleanValue BLOOD_SCENT = flag("bloodScent", "Monsters follow the smell of blood");
    private static final ModConfigSpec.BooleanValue HARD_NIGHTS = flag("hardNights", "More elite monsters on a full moon, hands shake harder without sleep");
    private static final ModConfigSpec.DoubleValue COMA_WAKE = B.comment("Chance to wake up alone when the coma ends, if not bleeding and blood is at least 30")
            .translation("shealthsystem.configuration.comaWakeChance").defineInRange("comaWakeChance", 0.15, 0.0, 1.0);

    public static final ModConfigSpec SPEC = B.build();

    public static float damage() { return get(DAMAGE); }
    public static float thirst() { return get(THIRST); }
    public static float bleeding() { return get(BLEEDING); }
    public static float infection() { return get(INFECTION); }
    public static float fracture() { return get(FRACTURE); }
    public static boolean lockSlots() { return get(LOCK_SLOTS); }
    public static boolean spoilage() { return get(SPOILAGE); }
    public static boolean containerDelay() { return get(CONTAINER_DELAY); }
    public static boolean coma() { return get(COMA); }
    public static boolean scars() { return get(SCARS); }
    public static boolean dirtyBandages() { return get(DIRTY_BANDAGES); }
    public static boolean bloodScent() { return get(BLOOD_SCENT); }
    public static boolean hardNights() { return get(HARD_NIGHTS); }
    public static float comaWakeChance() { return get(COMA_WAKE); }

    private static float get(ModConfigSpec.DoubleValue v) { return (float) (double) (SPEC.isLoaded() ? v.get() : v.getDefault()); }
    private static boolean get(ModConfigSpec.BooleanValue v) { return SPEC.isLoaded() ? v.get() : v.getDefault(); }

    private static ModConfigSpec.DoubleValue mul(String name, String comment) {
        return B.comment(comment).translation("shealthsystem.configuration." + name).defineInRange(name, 1.0, 0.0, 10.0);
    }

    private static ModConfigSpec.BooleanValue flag(String name, String comment) {
        return B.comment(comment).translation("shealthsystem.configuration." + name).define(name, true);
    }

    private Config() {}
}
