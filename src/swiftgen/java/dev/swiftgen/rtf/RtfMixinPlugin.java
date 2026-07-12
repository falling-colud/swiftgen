package dev.swiftgen.rtf;

import dev.swiftgen.core.ModIds;
import dev.swiftgen.core.RequiredModsMixinPlugin;

/**
 * Gates the ReTerraForged accelerator ({@code swiftgen.reterraforged.mixins.json}) on {@code reterraforged}
 * being present, so its string-targeted mixin (and the stub-typed cache it loads) never applies otherwise.
 */
public final class RtfMixinPlugin extends RequiredModsMixinPlugin {

    public RtfMixinPlugin() {
        super("ReTerraForged accelerator", ModIds.RETERRAFORGED);
    }
}
