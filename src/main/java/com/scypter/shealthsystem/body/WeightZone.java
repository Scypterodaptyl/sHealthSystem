package com.scypter.shealthsystem.body;

public enum WeightZone {
    GREEN, YELLOW, RED;

    public static final float YELLOW_KG = 35f;
    public static final float RED_KG = 60f;

    public static WeightZone of(float kg) {
        if (kg >= RED_KG) return RED;
        if (kg >= YELLOW_KG) return YELLOW;
        return GREEN;
    }
}
