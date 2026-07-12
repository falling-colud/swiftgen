package dev.swiftgen;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Client wiring: the config screen (Mods &rarr; Swiftgen &rarr; Config, NeoForge's generated UI). Swiftgen is a
 * worldgen mod, so it deliberately has no Sodium video-settings page - its options are not video options.
 */
@Mod(value = Swiftgen.MOD_ID, dist = Dist.CLIENT)
public final class SwiftgenClient {

    public SwiftgenClient(final IEventBus modBus, final ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
