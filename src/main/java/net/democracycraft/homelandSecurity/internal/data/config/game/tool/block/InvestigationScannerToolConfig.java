package net.democracycraft.homelandSecurity.internal.data.config.game.tool.block;

import net.democracycraft.homelandSecurity.internal.data.config.KeyedDescribableConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.PlayerCooldownToolConfig;
import org.jetbrains.annotations.NotNull;

public class InvestigationScannerToolConfig extends KeyedDescribableConfig implements PlayerCooldownToolConfig {
    // the scanner has no effect, but we use the effect duration of
    // PlayerEffectToolConfig to store scan cooldowns in the same tool registry map

    private final long cooldown;

    public InvestigationScannerToolConfig(
            @NotNull String descriptionMiniMessage,
            @NotNull String nameMiniMessage,
            @NotNull String namespace,
            @NotNull String key, long effectDurationMillis
    ) {
        super(descriptionMiniMessage, nameMiniMessage, namespace, key);
        this.cooldown = effectDurationMillis;
    }

    public InvestigationScannerToolConfig(
            @NotNull InvestigationScannerToolSettings settings
    ) {
        this(
                settings.descriptionMiniMessage(),
                settings.nameMiniMessage(),
                settings.namespace(),
                settings.key(),
                settings.cooldownDurationMillis()
        );
    }



    @Override
    public long getCooldownDurationMillis() {
        return cooldown;
    }
}
