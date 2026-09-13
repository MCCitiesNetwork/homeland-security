package net.democracycraft.homelandSecurity.internal.data.config.game;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/bail-config.yml}, as Configurate reads them.
 * {@link BailConfig} is built from this and is what the plugin uses; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record BailSettings(
        @Setting("enabled") boolean enabled,
        @Setting("rate-per-minute") double ratePerMinute,
        @Setting("minimum-bail") double minimumBail,
        @Setting("currency-symbol") String currencySymbol,
        @Setting("amount-decimals") int amountDecimals
) {
}
