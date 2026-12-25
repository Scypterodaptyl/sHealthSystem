package com.scypter.shealthsystem.event;

import com.scypter.shealthsystem.Config;
import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Blood scent and full moon nights. */
@EventBusSubscriber(modid = SHealthSystem.MODID)
public final class Threats {
    public static final float FULL_MOON_ELITES = 0.2f;

    public static boolean fullMoon(ServerLevel level, BlockPos pos) {
        return Config.hardNights() && level.dimension() == Level.OVERWORLD && level.isDarkOutside()
                && level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, pos) == MoonPhase.FULL_MOON;
    }

    public static double scentRadius(ServerPlayer p, HealthData d) {
        if (!Config.bloodScent() || p.isInWater()) return 0;
        double r = 0;
        for (int i = 0; i < HealthData.N; i++)
            r = Math.max(r, d.heavyBleed[i] ? 48 : d.lightBleed[i] ? 24 : d.dirtyDressing(i) ? 16 : 0);
        return p.level().isRainingAt(p.blockPosition().above()) ? r / 2 : r;
    }

    /** Mobs walk towards the blood; they attack only once they notice the player themselves. */
    public static int lure(ServerPlayer p, HealthData d) {
        double r = scentRadius(p, d);
        if (r <= 0) return 0;
        int n = 0;
        for (PathfinderMob m : p.level().getEntitiesOfClass(PathfinderMob.class, new AABB(p.blockPosition()).inflate(r, 12, r),
                m -> m instanceof Enemy && !(m instanceof NeutralMob) && !(m instanceof Warden) && m.getTarget() == null && !m.isNoAi())) {
            double dist = m.distanceToSqr(p);
            if (dist > r * r || dist < 36) continue;
            if (m.getNavigation().moveTo(p, 1.0)) n++;
        }
        return n;
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0 || !p.isAlive() || p.isCreative() || p.isSpectator()) return;
        HealthData d = ModAttachments.get(p);
        long now = p.level().getGameTime();
        if (lure(p, d) > 0 && now - d.lastScentTime > 20 * 90) {
            d.lastScentTime = now;
            p.displayClientMessage(Component.translatable("msg.shealthsystem.blood_scent").withStyle(ChatFormatting.DARK_RED), true);
        }
        boolean moon = fullMoon(p.level(), p.blockPosition());
        if (moon && !d.moonWarned) p.displayClientMessage(Component.translatable("msg.shealthsystem.full_moon").withStyle(ChatFormatting.DARK_RED), false);
        d.moonWarned = moon;
    }

    private Threats() {}
}
