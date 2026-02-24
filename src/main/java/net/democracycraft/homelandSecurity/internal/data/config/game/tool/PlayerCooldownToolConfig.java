package net.democracycraft.homelandSecurity.internal.data.config.game.tool;

import net.democracycraft.democracyLib.api.config.ConfigValue;

public interface PlayerCooldownToolConfig {
    @ConfigValue(fieldName = "cooldown-duration-millis", comment = "The tool cooldown duration in milliseconds.")
    long getCooldownDurationMillis();
}
