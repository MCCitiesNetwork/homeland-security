package net.democracycraft.homelandSecurity.internal.data.config.game.tool;

import net.democracycraft.democracyLib.api.config.ConfigValue;

public interface PlayerEffectToolConfig {
    @ConfigValue(fieldName = "effect-duration-millis", comment = "The duration of the effect applied by the tool in milliseconds.")
    double getEffectDurationMillis();
}
