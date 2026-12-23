package com.scypter.shealthsystem.client;

import com.scypter.shealthsystem.SHealthSystem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = SHealthSystem.MODID, dist = Dist.CLIENT)
public final class SHealthSystemClient {
    public SHealthSystemClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
