package com.scypter.shealthsystem.body;

import net.minecraft.util.RandomSource;

public final class BloodType {
    public static final String[] NAMES = {"O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+"};

    private static final int[] WEIGHT = {7, 37, 6, 36, 2, 9, 1, 2};
    public static final int O_NEG = 0;

    public static String name(int t) { return t >= 0 && t < 8 ? NAMES[t] : "?"; }

    public static int random(RandomSource r) {
        int total = 0;
        for (int w : WEIGHT) total += w;
        int x = r.nextInt(total);
        for (int i = 0; i < 8; i++) { x -= WEIGHT[i]; if (x < 0) return i; }
        return 1;
    }

    public static boolean compatible(int donor, int recipient) {
        if (donor < 0 || recipient < 0) return false;
        int dAbo = donor >> 1, rAbo = recipient >> 1;
        boolean dRh = (donor & 1) != 0, rRh = (recipient & 1) != 0;
        return (dAbo & ~rAbo) == 0 && (!dRh || rRh);
    }

    private BloodType() {}
}
