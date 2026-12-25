package com.scypter.shealthsystem.body;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.util.ValueIOSerializable;

public class HealthData implements ValueIOSerializable {
    public static final int N = BodyPart.VALUES.length;
    public static final float BLACKED_DISPERSION = 0.7f;
    public static final float OVERDOSE = 60f;

    public final float[] hp = new float[N];
    public final float[] maxHp = new float[N];

    public static final int DRESSING_CLEAN = 20 * 60 * 6, WOUND_HEAL = 20 * 60 * 10, SCAR_HEAL = 24000, MAX_SCARS = 3;
    /** Age of the bandage in ticks, 0 without one. */
    public final int[] dressing = new int[N];
    public final int[] woundTicks = new int[N];
    public final int[] scar = new int[N];
    /** Ticks left of a scar treatment, 0 when not treated. */
    public final int[] scarHeal = new int[N];
    public final boolean[] lightBleed = new boolean[N];
    public final boolean[] heavyBleed = new boolean[N];
    public final boolean[] fracture = new boolean[N];
    public final int[] freshWound = new int[N];

    public final int[] arrows = new int[N];

    public final boolean[] burn = new boolean[N];

    public float hydration = 100f;
    public float legStamina = 100f;
    public float armStamina = 100f;
    public boolean legsExhausted;
    public float stress;
    public float weight;

    public int painkillerTicks;
    public int shockTicks;
    public int postShockTicks;
    public int concussionTicks;
    public int tinnitusTicks;
    public int dryMouthTicks;
    public int parasiteTicks;
    public int pendingInfectionTicks;
    public boolean infected;
    public boolean fever;
    public int starveTicks;

    public float blood = 100f;

    public int awakeTicks;

    public int zombieStage;
    public int zombieTicks;
    public int poisonTicks;

    public int bloodType = -1;

    public int reactionTicks;

    public boolean bloodKnown;

    public float toxicity;

    public float tolerance;

    public int stimTicks;

    public boolean badAir;
    public boolean reactionSevere;

    public int comaTicks;

    public boolean comaAdrenaline;

    public float addiction;
    public int sinceDose;

    public float wetness;
    public float bodyTemp = 36.6f;

    public transient float lastHit;

    public transient boolean comaUsed;

    public int treatSlot = -1;
    public int treatPart = -1;
    public int treatTicks;
    public int treatTotal;
    public boolean treatCritical;
    public transient int treatHotbar = -1;
    public transient net.minecraft.world.item.Item treatItem;
    public transient java.util.UUID treatTarget;
    public transient java.util.UUID dragTarget;

    public float foodHeat;

    public transient long lastHealTime = -1000;
    public transient long lastAidTime = -1000;
    public transient long lastScentTime = -10000;
    public transient boolean moonWarned;

    public float tension;
    public transient boolean pulling;
    public transient float lastYaw, lastPitch;
    public transient int breathSoundTicks;
    public transient int holdTicks, restTicks;
    public transient float pullProgress;

    public transient boolean dirty = true;
    public transient boolean pendingDeath;

    public transient int deathCause;

    public transient int breathTicks;

    public HealthData() {
        reset();
    }

    public void reset() {
        for (BodyPart p : BodyPart.VALUES) {
            hp[p.ordinal()] = p.baseMax;
            maxHp[p.ordinal()] = p.baseMax;
            lightBleed[p.ordinal()] = false;
            heavyBleed[p.ordinal()] = false;
            fracture[p.ordinal()] = false;
            freshWound[p.ordinal()] = 0;
            arrows[p.ordinal()] = 0;
            burn[p.ordinal()] = false;
            dressing[p.ordinal()] = woundTicks[p.ordinal()] = scar[p.ordinal()] = scarHeal[p.ordinal()] = 0;
        }
        comaTicks = 0;
        comaAdrenaline = false;
        comaUsed = false;
        lastHit = 0;
        addiction = 0;
        sinceDose = 0;
        wetness = 0;
        bodyTemp = 36.6f;
        hydration = 100f;
        legStamina = armStamina = 100f;
        legsExhausted = false;
        stress = 0;
        painkillerTicks = shockTicks = postShockTicks = concussionTicks = tinnitusTicks = 0;
        dryMouthTicks = parasiteTicks = pendingInfectionTicks = starveTicks = 0;
        infected = fever = false;
        blood = 100f;
        awakeTicks = zombieTicks = poisonTicks = 0;
        zombieStage = 0;
        reactionTicks = 0;
        toxicity = tolerance = 0;
        stimTicks = 0;
        badAir = false;
        reactionSevere = false;
        pendingDeath = false;
        deathCause = 0;
        foodHeat = 0;
        treatSlot = treatPart = -1;
        treatTarget = null;
        treatTicks = treatTotal = 0;
        dirty = true;
    }

    public float hp(BodyPart p) { return hp[p.ordinal()]; }
    public float max(BodyPart p) { return maxHp[p.ordinal()]; }
    public float frac(BodyPart p) { return max(p) <= 0 ? 0 : hp(p) / max(p); }
    public boolean blacked(BodyPart p) { return hp(p) <= 0f; }

    public float totalHp() { float t = 0; for (float v : hp) t += Math.max(0, v); return t; }
    public float totalMax() { float t = 0; for (float v : maxHp) t += v; return t; }

    public boolean painSuppressed() { return painkillerTicks > 0 || shockTicks > 0; }

    public boolean legImpaired(BodyPart leg) { return blacked(leg) || fracture[leg.ordinal()]; }
    public boolean armImpaired(BodyPart arm) { return blacked(arm) || fracture[arm.ordinal()] || frac(arm) < 0.35f; }

    public int impairedLegs() {
        if (painSuppressed()) return 0;
        int c = 0;
        if (legImpaired(BodyPart.LEFT_LEG)) c++;
        if (legImpaired(BodyPart.RIGHT_LEG)) c++;
        return c;
    }

    public boolean anyFracture() { for (boolean b : fracture) if (b) return true; return false; }
    public boolean anyBleeding() { for (int i = 0; i < N; i++) if (lightBleed[i] || heavyBleed[i]) return true; return false; }

    public boolean dirtyDressing(int i) { return dressing[i] >= DRESSING_CLEAN; }
    public boolean anyDirtyDressing() { for (int i = 0; i < N; i++) if (dirtyDressing(i)) return true; return false; }

    /** Puts a fresh bandage on; a new wound starts healing from scratch. */
    public void dress(int i, boolean newWound) {
        dressing[i] = 1;
        if (newWound || woundTicks[i] <= 0) woundTicks[i] = WOUND_HEAL;
        dirty = true;
    }

    public void addScar(int i) { scar[i] = Math.min(MAX_SCARS, scar[i] + 1); scarHeal[i] = 0; dirty = true; }
    public boolean scarred(BodyPart p) { return scar[p.ordinal()] > 0 || maxHp[p.ordinal()] < p.baseMax - 0.01f; }
    public float fractureRisk(BodyPart p) { return 1f + 0.5f * scar[p.ordinal()]; }

    public void healScar(BodyPart p) {
        int i = p.ordinal();
        maxHp[i] = scar[i] > 1 ? maxHp[i] + (p.baseMax - maxHp[i]) / scar[i] : p.baseMax;
        scar[i] = Math.max(0, scar[i] - 1);
        scarHeal[i] = 0;
        dirty = true;
    }

    public boolean overdosed() { return toxicity >= OVERDOSE; }

    public boolean criticalTreatment() { return treatPart >= 0 && treatCritical; }

    public boolean anyBurn() { for (boolean b : burn) if (b) return true; return false; }
    public int burnCount() { int c = 0; for (boolean b : burn) if (b) c++; return c; }
    public boolean inComa() { return comaTicks > 0; }

    public boolean crawling() { return !painSuppressed() && legImpaired(BodyPart.LEFT_LEG) && legImpaired(BodyPart.RIGHT_LEG); }

    public boolean armsCrippled() {
        return !painSuppressed() && (blacked(BodyPart.LEFT_ARM) || frac(BodyPart.LEFT_ARM) < 0.25f) && (blacked(BodyPart.RIGHT_ARM) || frac(BodyPart.RIGHT_ARM) < 0.25f);
    }

    public float withdrawal() {
        if (addiction < 25f || painkillerTicks > 0 || stimTicks > 0) return 0f;
        return Math.max(0f, Math.min(1f, (sinceDose - 20 * 120) / (20f * 120))) * Math.min(1f, addiction / 60f);
    }
    public boolean shivering() { return bodyTemp < 35.6f; }
    public boolean hypothermia() { return bodyTemp < 34.5f; }

    public boolean anyArrow() { for (int a : arrows) if (a > 0) return true; return false; }

    public float fatigue() { return Math.max(0f, Math.min(1f, (awakeTicks - 30000) / 18000f)); }

    public float staminaCap() { return 100f - 45f * fatigue() - (hypothermia() ? 30f : 0f); }
    public boolean feverish() { return fever || zombieStage >= 2 || reactionTicks > 0; }

    public WeightZone weightZone() { return WeightZone.of(weight); }

    public boolean canSprint(int foodLevel) {
        if (legsExhausted) return false;
        if (weightZone() == WeightZone.RED) return false;
        if (foodLevel <= 6) return false;
        if (impairedLegs() > 0) return false;
        if (anyArrow()) return false;
        if (criticalTreatment()) return false;
        if (inComa() || crawling()) return false;
        return painSuppressed() || !anyLegFracture();
    }

    public boolean anyLegFracture() { return fracture[BodyPart.LEFT_LEG.ordinal()] || fracture[BodyPart.RIGHT_LEG.ordinal()]; }

    public boolean canJump() {
        return impairedLegs() < 2 && !criticalTreatment() && !inComa();
    }

    public boolean damage(BodyPart part, float amount) {
        if (amount <= 0) return false;
        dirty = true;
        int i = part.ordinal();
        if (hp[i] <= 0f && !part.vital) {
            return disperse(amount * BLACKED_DISPERSION);
        }
        float before = hp[i];
        hp[i] = Math.max(0f, hp[i] - amount);
        if (part.vital && hp[i] <= 0f) return true;
        float overflow = amount - before;
        if (overflow > 0 && !part.vital) {
            return disperse(overflow * BLACKED_DISPERSION);
        }
        return false;
    }

    public boolean disperse(float amount) {
        if (amount <= 0) return false;
        dirty = true;
        int alive = 0;
        for (float v : hp) if (v > 0) alive++;
        if (alive == 0) return true;
        float each = amount / alive;
        boolean dead = false;
        for (BodyPart p : BodyPart.VALUES) {
            int i = p.ordinal();
            if (hp[i] > 0) {
                hp[i] = Math.max(0f, hp[i] - each);
                if (p.vital && hp[i] <= 0f) dead = true;
            }
        }
        return dead;
    }

    public void heal(float amount) {
        if (amount <= 0) return;
        float missing = 0;
        for (int i = 0; i < N; i++) if (hp[i] > 0) missing += maxHp[i] - hp[i];
        if (missing <= 0) return;
        for (int i = 0; i < N; i++) {
            if (hp[i] > 0) {
                float m = maxHp[i] - hp[i];
                hp[i] = Math.min(maxHp[i], hp[i] + amount * (m / missing));
            }
        }
        dirty = true;
    }

    public boolean vitalDead() {
        return hp[BodyPart.HEAD.ordinal()] <= 0f || hp[BodyPart.THORAX.ordinal()] <= 0f;
    }

    @Override
    public void serialize(ValueOutput out) {
        for (BodyPart p : BodyPart.VALUES) {
            int i = p.ordinal();
            ValueOutput c = out.child(p.id);
            c.putFloat("hp", hp[i]);
            c.putFloat("max", maxHp[i]);
            c.putBoolean("lb", lightBleed[i]);
            c.putBoolean("hb", heavyBleed[i]);
            c.putBoolean("fr", fracture[i]);
            c.putInt("fw", freshWound[i]);
            c.putInt("ar", arrows[i]);
            c.putBoolean("bu", burn[i]);
            c.putInt("dr", dressing[i]);
            c.putInt("wt", woundTicks[i]);
            c.putInt("sc", scar[i]);
            c.putInt("sh", scarHeal[i]);
        }
        out.putInt("coma", comaTicks);
        out.putInt("shock", shockTicks);
        out.putInt("postShock", postShockTicks);
        out.putInt("concussion", concussionTicks);
        out.putInt("tinnitus", tinnitusTicks);
        out.putBoolean("comaAdr", comaAdrenaline);
        out.putFloat("addiction", addiction);
        out.putInt("sinceDose", sinceDose);
        out.putFloat("wetness", wetness);
        out.putFloat("bodyTemp", bodyTemp);
        out.putFloat("hydration", hydration);
        out.putFloat("legStamina", legStamina);
        out.putFloat("armStamina", armStamina);
        out.putFloat("stress", stress);
        out.putInt("painkiller", painkillerTicks);
        out.putInt("dryMouth", dryMouthTicks);
        out.putInt("parasites", parasiteTicks);
        out.putInt("pendingInfection", pendingInfectionTicks);
        out.putBoolean("infected", infected);
        out.putBoolean("fever", fever);
        out.putInt("starve", starveTicks);
        out.putFloat("blood", blood);
        out.putInt("awake", awakeTicks);
        out.putInt("zStage", zombieStage);
        out.putInt("zTicks", zombieTicks);
        out.putInt("poison", poisonTicks);
        out.putInt("bloodType", bloodType);
        out.putInt("reaction", reactionTicks);
        out.putBoolean("reactionSevere", reactionSevere);
        out.putBoolean("bloodKnown", bloodKnown);
        out.putFloat("toxicity", toxicity);
        out.putFloat("tolerance", tolerance);
        out.putInt("stim", stimTicks);
        out.putFloat("foodHeat", foodHeat);
    }

    @Override
    public void deserialize(ValueInput in) {
        for (BodyPart p : BodyPart.VALUES) {
            int i = p.ordinal();
            ValueInput c = in.childOrEmpty(p.id);
            maxHp[i] = c.getFloatOr("max", p.baseMax);
            hp[i] = c.getFloatOr("hp", maxHp[i]);
            lightBleed[i] = c.getBooleanOr("lb", false);
            heavyBleed[i] = c.getBooleanOr("hb", false);
            fracture[i] = c.getBooleanOr("fr", false);
            freshWound[i] = c.getIntOr("fw", 0);
            arrows[i] = c.getIntOr("ar", 0);
            burn[i] = c.getBooleanOr("bu", false);
            dressing[i] = c.getIntOr("dr", 0);
            woundTicks[i] = c.getIntOr("wt", 0);
            scar[i] = c.getIntOr("sc", 0);
            scarHeal[i] = c.getIntOr("sh", 0);
        }
        comaTicks = in.getIntOr("coma", 0);
        shockTicks = in.getIntOr("shock", 0);
        postShockTicks = in.getIntOr("postShock", 0);
        concussionTicks = in.getIntOr("concussion", 0);
        tinnitusTicks = in.getIntOr("tinnitus", 0);
        comaAdrenaline = in.getBooleanOr("comaAdr", false);
        addiction = in.getFloatOr("addiction", 0f);
        sinceDose = in.getIntOr("sinceDose", 0);
        wetness = in.getFloatOr("wetness", 0f);
        bodyTemp = in.getFloatOr("bodyTemp", 36.6f);
        hydration = in.getFloatOr("hydration", 100f);
        legStamina = in.getFloatOr("legStamina", 100f);
        armStamina = in.getFloatOr("armStamina", 100f);
        stress = in.getFloatOr("stress", 0f);
        painkillerTicks = in.getIntOr("painkiller", 0);
        dryMouthTicks = in.getIntOr("dryMouth", 0);
        parasiteTicks = in.getIntOr("parasites", 0);
        pendingInfectionTicks = in.getIntOr("pendingInfection", 0);
        infected = in.getBooleanOr("infected", false);
        fever = in.getBooleanOr("fever", false);
        starveTicks = in.getIntOr("starve", 0);
        blood = in.getFloatOr("blood", 100f);
        awakeTicks = in.getIntOr("awake", 0);
        zombieStage = in.getIntOr("zStage", 0);
        zombieTicks = in.getIntOr("zTicks", 0);
        poisonTicks = in.getIntOr("poison", 0);
        bloodType = in.getIntOr("bloodType", -1);
        reactionTicks = in.getIntOr("reaction", 0);
        reactionSevere = in.getBooleanOr("reactionSevere", false);
        bloodKnown = in.getBooleanOr("bloodKnown", false);
        toxicity = in.getFloatOr("toxicity", 0f);
        tolerance = in.getFloatOr("tolerance", 0f);
        stimTicks = in.getIntOr("stim", 0);
        foodHeat = in.getFloatOr("foodHeat", 0f);
        dirty = true;
    }

    public void write(FriendlyByteBuf buf) {
        for (int i = 0; i < N; i++) {
            buf.writeFloat(hp[i]);
            buf.writeFloat(maxHp[i]);
            int flags = (lightBleed[i] ? 1 : 0) | (heavyBleed[i] ? 2 : 0) | (fracture[i] ? 4 : 0) | (freshWound[i] > 0 ? 8 : 0) | (burn[i] ? 16 : 0)
                    | (dressing[i] > 0 ? 32 : 0) | (dirtyDressing(i) ? 64 : 0);
            buf.writeByte(flags);
            buf.writeByte(arrows[i]);
            buf.writeByte(scar[i]);
            buf.writeVarInt(scarHeal[i]);
        }
        buf.writeFloat(hydration);
        buf.writeFloat(legStamina);
        buf.writeFloat(armStamina);
        buf.writeBoolean(legsExhausted);
        buf.writeFloat(stress);
        buf.writeFloat(weight);
        buf.writeVarInt(painkillerTicks);
        buf.writeVarInt(shockTicks);
        buf.writeVarInt(postShockTicks);
        buf.writeVarInt(concussionTicks);
        buf.writeVarInt(tinnitusTicks);
        buf.writeVarInt(dryMouthTicks);
        buf.writeVarInt(parasiteTicks);
        buf.writeBoolean(infected);
        buf.writeBoolean(fever);
        buf.writeBoolean(pendingInfectionTicks > 0);
        buf.writeVarInt(treatPart + 1);
        buf.writeVarInt(treatTicks);
        buf.writeVarInt(treatTotal);
        buf.writeFloat(blood);
        buf.writeVarInt(awakeTicks);
        buf.writeVarInt(zombieStage);
        buf.writeVarInt(poisonTicks);
        buf.writeVarInt(bloodType + 1);
        buf.writeVarInt(reactionTicks);
        buf.writeBoolean(reactionSevere);
        buf.writeBoolean(bloodKnown);
        buf.writeFloat(toxicity);
        buf.writeFloat(tolerance);
        buf.writeVarInt(stimTicks);
        buf.writeBoolean(badAir);
        buf.writeBoolean(treatCritical);
        buf.writeFloat(tension);
        buf.writeVarInt(treatSlot + 3);
        buf.writeVarInt(comaTicks);
        buf.writeBoolean(comaAdrenaline);
        buf.writeFloat(addiction);
        buf.writeVarInt(sinceDose);
        buf.writeFloat(wetness);
        buf.writeFloat(bodyTemp);
    }

    public static HealthData read(FriendlyByteBuf buf) {
        HealthData d = new HealthData();
        for (int i = 0; i < N; i++) {
            d.hp[i] = buf.readFloat();
            d.maxHp[i] = buf.readFloat();
            int f = buf.readByte();
            d.lightBleed[i] = (f & 1) != 0;
            d.heavyBleed[i] = (f & 2) != 0;
            d.fracture[i] = (f & 4) != 0;
            d.freshWound[i] = (f & 8) != 0 ? 1 : 0;
            d.burn[i] = (f & 16) != 0;
            d.arrows[i] = buf.readByte();
            d.dressing[i] = (f & 64) != 0 ? DRESSING_CLEAN : (f & 32) != 0 ? 1 : 0;
            d.scar[i] = buf.readByte();
            d.scarHeal[i] = buf.readVarInt();
        }
        d.hydration = buf.readFloat();
        d.legStamina = buf.readFloat();
        d.armStamina = buf.readFloat();
        d.legsExhausted = buf.readBoolean();
        d.stress = buf.readFloat();
        d.weight = buf.readFloat();
        d.painkillerTicks = buf.readVarInt();
        d.shockTicks = buf.readVarInt();
        d.postShockTicks = buf.readVarInt();
        d.concussionTicks = buf.readVarInt();
        d.tinnitusTicks = buf.readVarInt();
        d.dryMouthTicks = buf.readVarInt();
        d.parasiteTicks = buf.readVarInt();
        d.infected = buf.readBoolean();
        d.fever = buf.readBoolean();
        d.pendingInfectionTicks = buf.readBoolean() ? 1 : 0;
        d.treatPart = buf.readVarInt() - 1;
        d.treatTicks = buf.readVarInt();
        d.treatTotal = buf.readVarInt();
        d.blood = buf.readFloat();
        d.awakeTicks = buf.readVarInt();
        d.zombieStage = buf.readVarInt();
        d.poisonTicks = buf.readVarInt();
        d.bloodType = buf.readVarInt() - 1;
        d.reactionTicks = buf.readVarInt();
        d.reactionSevere = buf.readBoolean();
        d.bloodKnown = buf.readBoolean();
        d.toxicity = buf.readFloat();
        d.tolerance = buf.readFloat();
        d.stimTicks = buf.readVarInt();
        d.badAir = buf.readBoolean();
        d.treatCritical = buf.readBoolean();
        d.tension = buf.readFloat();
        d.treatSlot = buf.readVarInt() - 3;
        d.comaTicks = buf.readVarInt();
        d.comaAdrenaline = buf.readBoolean();
        d.addiction = buf.readFloat();
        d.sinceDose = buf.readVarInt();
        d.wetness = buf.readFloat();
        d.bodyTemp = buf.readFloat();
        return d;
    }
}
