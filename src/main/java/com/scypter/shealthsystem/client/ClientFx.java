package com.scypter.shealthsystem.client;

import com.scypter.shealthsystem.network.ScreenFxPayload;

public final class ClientFx {
    public static int blinkTicks;
    public static int blinkMax = 1;
    public static int painFlashTicks;
    public static int faintTicks;
    public static int faintMax = 1;
    public static int coughTicks;
    public static int searchTicks, searchMax = 1;

    public static boolean extracting, pulling;
    public static int extractStart;

    public static void handle(ScreenFxPayload p) {
        switch (p.kind()) {
            case ScreenFxPayload.HEADSHOT_BLINK -> { blinkTicks = p.ticks(); blinkMax = Math.max(1, p.ticks()); }
            case ScreenFxPayload.PAIN_FLASH -> painFlashTicks = p.ticks();
            case ScreenFxPayload.COUGH -> coughTicks = p.ticks();
            case ScreenFxPayload.FAINT -> { faintTicks = p.ticks(); faintMax = Math.max(1, p.ticks()); }
            case ScreenFxPayload.SEARCH -> { searchTicks = p.ticks(); searchMax = Math.max(1, p.ticks()); }
            default -> {}
        }
    }

    public static void tick() {
        if (blinkTicks > 0) blinkTicks--;
        if (painFlashTicks > 0) painFlashTicks--;
        if (faintTicks > 0) faintTicks--;
        if (coughTicks > 0) coughTicks--;
        if (searchTicks > 0) searchTicks--;
    }

    private ClientFx() {}
}
