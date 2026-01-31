package net.democracycraft.homelandSecurity.internal.data.config.game.tool;

import net.democracycraft.democracyLib.api.config.ConfigValue;

public interface PlayerEffectToolConfig {
    @ConfigValue(fieldName = "effect-duration-millis")
    long getEffectDurationMillis();
}
