package com.scypter.shealthsystem.event;

import com.scypter.shealthsystem.SHealthSystem;
import net.minecraft.server.level.ServerPlayer;

public final class Advancements {
    public static void grant(ServerPlayer p, String name) {
        var holder = p.level().getServer().getAdvancements().get(SHealthSystem.id(name));
        if (holder != null) p.getAdvancements().award(holder, "done");
    }

    private Advancements() {}
}
