package com.scypter.shealthsystem.client;

import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;

import java.util.ArrayList;
import java.util.List;

public final class StatusList {
    public record Entry(int icon, int color, String key, int seconds) {}

    public static final int BLEED = 0, HEAVY_BLEED = 1, FRACTURE = 2, PAINKILLER = 3, TOURNIQUET = 4, STRESS = 5, INFECTION = 6,
            THIRST = 7, HUNGER = 8, CONCUSSION = 9, TINNITUS = 10, SHOCK = 11, PARASITES = 12, FEVER = 13, EXHAUSTED = 14, DRY = 15;

    public static List<Entry> collect(HealthData d, int food) {
        List<Entry> l = new ArrayList<>();
        boolean heavy = false, light = false, fresh = false;
        for (BodyPart p : BodyPart.VALUES) {
            heavy |= d.heavyBleed[p.ordinal()];
            light |= d.lightBleed[p.ordinal()];
            fresh |= d.freshWound[p.ordinal()] > 0;
        }
        if (heavy) l.add(new Entry(HEAVY_BLEED, 0xFFE5342E, "heavy_bleed", -1));
        if (light) l.add(new Entry(BLEED, 0xFFF0706A, "bleed", -1));
        if (d.anyFracture()) l.add(new Entry(FRACTURE, 0xFFF2EEE6, "fracture", -1));
        if (fresh) l.add(new Entry(TOURNIQUET, 0xFFF0A040, "fresh_wound", -1));
        if (d.painkillerTicks > 0) l.add(new Entry(PAINKILLER, 0xFF7FE09A, "painkiller", d.painkillerTicks / 20));
        if (d.shockTicks > 0) l.add(new Entry(SHOCK, 0xFFFFE066, "shock", d.shockTicks / 20));
        if (d.postShockTicks > 0) l.add(new Entry(SHOCK, 0xFF9C8A5A, "post_shock", d.postShockTicks / 20));
        if (d.concussionTicks > 0) l.add(new Entry(CONCUSSION, 0xFFB0B8FF, "concussion", d.concussionTicks / 20));
        if (d.tinnitusTicks > 0) l.add(new Entry(TINNITUS, 0xFFD8D8D8, "tinnitus", d.tinnitusTicks / 20));
        if (d.fever || d.zombieStage >= 2) l.add(new Entry(FEVER, 0xFFFF7A4A, "fever", -1));
        if (d.infected) l.add(new Entry(INFECTION, 0xFFA5CF4A, "infection", -1));
        else if (d.pendingInfectionTicks > 0) l.add(new Entry(INFECTION, 0xFFCDBB76, "dirty_wound", -1));
        if (d.parasiteTicks > 0) l.add(new Entry(PARASITES, 0xFF7DB04E, "parasites", -1));
        if (d.inComa()) l.add(new Entry(SHOCK, 0xFFB01818, "coma", d.comaTicks / 20));
        if (d.anyDirtyDressing()) l.add(new Entry(BLEED, 0xFFA88A50, "dirty_bandage", -1));
        if (d.anyBurn()) l.add(new Entry(FEVER, 0xFFFF9030, "burn", -1));
        if (d.withdrawal() > 0f) l.add(new Entry(STRESS, 0xFFB060D0, "withdrawal", -1));
        else if (d.addiction >= 25f) l.add(new Entry(PAINKILLER, 0xFF9A7AA8, "dependency", -1));
        if (d.wetness > 30f) l.add(new Entry(THIRST, 0xFF6A9AD0, "wet", -1));
        if (d.hypothermia()) l.add(new Entry(DRY, 0xFF9AD0FF, "hypothermia", -1));
        else if (d.shivering()) l.add(new Entry(DRY, 0xFFC0E0FF, "cold", -1));
        if (d.crawling()) l.add(new Entry(FRACTURE, 0xFFB04040, "crawling", -1));
        if (d.hydration < 25) l.add(new Entry(THIRST, d.hydration <= 0 ? 0xFFE5534B : 0xFF5DB8E8, d.hydration <= 0 ? "severe_dehydration" : "dehydration", -1));
        if (food <= 6) l.add(new Entry(HUNGER, food <= 0 ? 0xFFE5534B : 0xFFE0A050, food <= 0 ? "starvation" : "hunger", -1));
        if (d.dryMouthTicks > 0) l.add(new Entry(DRY, 0xFFD8B98A, "dry_mouth", d.dryMouthTicks / 20));
        if (d.legsExhausted) l.add(new Entry(EXHAUSTED, 0xFFE0C040, "exhausted", -1));
        int arrows = 0;
        for (int a : d.arrows) arrows += a;
        if (arrows > 0) l.add(new Entry(BLEED, 0xFFE8C080, "arrow", -1));
        if (d.blood < 70f) l.add(new Entry(HEAVY_BLEED, d.blood < 40f ? 0xFFB01818 : 0xFFD06060, d.blood < 40f ? "dizzy" : "pale", -1));
        if (d.poisonTicks > 0) l.add(new Entry(PARASITES, 0xFF9DBB3A, "food_poisoning", d.poisonTicks / 20));
        if (d.zombieStage >= 3) l.add(new Entry(INFECTION, 0xFF3F8F2A, "virus_terminal", -1));
        if (d.reactionTicks > 0) l.add(new Entry(FEVER, d.reactionSevere ? 0xFFE03050 : 0xFFE0A070, d.reactionSevere ? "transfusion_reaction" : "transfusion_mild", d.reactionTicks / 20));
        if (d.overdosed()) l.add(new Entry(PARASITES, 0xFFD070E0, "overdose", -1));
        else if (d.toxicity > 30f) l.add(new Entry(PARASITES, 0xFFB090C0, "intoxicated", -1));
        if (d.tolerance >= 4f) l.add(new Entry(PAINKILLER, 0xFF8FA08F, "tolerance", -1));
        if (d.stimTicks > 0) l.add(new Entry(EXHAUSTED, 0xFF60E0E0, "stimulant", d.stimTicks / 20));
        if (d.badAir) l.add(new Entry(DRY, 0xFF9AA08A, "bad_air", -1));
        if (d.fatigue() > 0.05f) l.add(new Entry(EXHAUSTED, 0xFF8090C0, "sleep_deprived", -1));
        if (d.stress > 35) l.add(new Entry(STRESS, 0xFFC58BFF, "stress", -1));
        return l;
    }

    private StatusList() {}
}
