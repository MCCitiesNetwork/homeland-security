package com.minecraftcitiesnetwork.homelandsecurity.jail.mine;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import java.util.List;

/**
 * The settings in {@code game-config/jail-mine-config.yml}, as Configurate reads them.
 * {@link JailMineConfig} is built from this and is what the plugin uses; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record JailMineSettings(
        @Setting("blocks") @Required @NotNull List<String> blocks,
        @Setting("time-per-block") @Required @NotNull List<String> timePerBlock,
        @Setting("drop-items") boolean dropItems
) {
}
