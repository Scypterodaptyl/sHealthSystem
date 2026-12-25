package com.scypter.shealthsystem.client;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;

public final class ClientConfig {
    public enum Corner implements TranslatableEnum {
        BOTTOM_LEFT, BOTTOM_RIGHT, TOP_LEFT, TOP_RIGHT;

        boolean right() { return this == BOTTOM_RIGHT || this == TOP_RIGHT; }
        boolean top() { return this == TOP_LEFT || this == TOP_RIGHT; }

        @Override
        public Component getTranslatedName() { return Component.translatable("shealthsystem.corner." + name().toLowerCase(java.util.Locale.ROOT)); }
    }

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    static final ModConfigSpec.EnumValue<Corner> CORNER = key("hudCorner", "Screen corner of the health panel").defineEnum("hudCorner", Corner.BOTTOM_LEFT);
    static final ModConfigSpec.IntValue X = key("hudOffsetX", "Distance from the side of the screen").defineInRange("hudOffsetX", 8, 0, 2000);
    static final ModConfigSpec.IntValue Y = key("hudOffsetY", "Distance from the top or bottom of the screen").defineInRange("hudOffsetY", 12, 0, 2000);
    static final ModConfigSpec.DoubleValue SCALE = key("hudScale", "Size of the health panel").defineInRange("hudScale", 1.0, 0.5, 2.0);
    static final ModConfigSpec.BooleanValue AUTO_FIT = key("hudAutoFit", "Shrink the panel if it would cover the hotbar").define("hudAutoFit", true);
    public static final ModConfigSpec SPEC = B.build();

    private static ModConfigSpec.Builder key(String name, String comment) {
        return B.comment(comment).translation("shealthsystem.configuration." + name);
    }

    private ClientConfig() {}
}
