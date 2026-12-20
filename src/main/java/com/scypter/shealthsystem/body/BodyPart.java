package com.scypter.shealthsystem.body;

public enum BodyPart {
    HEAD("head", 35f, true),
    THORAX("thorax", 70f, true),
    STOMACH("stomach", 70f, false),
    LEFT_ARM("left_arm", 60f, false),
    RIGHT_ARM("right_arm", 60f, false),
    LEFT_LEG("left_leg", 65f, false),
    RIGHT_LEG("right_leg", 65f, false);

    public static final BodyPart[] VALUES = values();
    public static final float TOTAL_MAX;
    static {
        float t = 0;
        for (BodyPart p : VALUES) t += p.baseMax;
        TOTAL_MAX = t;
    }

    public final String id;
    public final float baseMax;
    public final boolean vital;

    BodyPart(String id, float baseMax, boolean vital) {
        this.id = id;
        this.baseMax = baseMax;
        this.vital = vital;
    }

    public boolean isArm() { return this == LEFT_ARM || this == RIGHT_ARM; }
    public boolean isLeg() { return this == LEFT_LEG || this == RIGHT_LEG; }
    public boolean isLimb() { return isArm() || isLeg(); }

    public static BodyPart byId(String id) {
        for (BodyPart p : VALUES) if (p.id.equalsIgnoreCase(id)) return p;
        return null;
    }
}
