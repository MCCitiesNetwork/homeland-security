package net.democracycraft.homelandSecurity.internal.data.config.game.tool.block;

import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.data.config.KeyedDescribableConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.PlayerEffectToolConfig;
import org.jetbrains.annotations.NotNull;

@Configurable(name = "GeneratedInvestigationScannerToolConfig")
public class InvestigationScannerToolConfig extends KeyedDescribableConfig implements PlayerEffectToolConfig {
    // the scanner has no effect, but we use the effect duration of
    // PlayerEffectToolConfig to store scan cooldowns in the same tool registry map

    private final long effectDurationMillis;

    public InvestigationScannerToolConfig(
            @NotNull String descriptionMiniMessage,
            @NotNull String nameMiniMessage,
            @NotNull String namespace,
            @NotNull String key, long effectDurationMillis
    ) {
        super(descriptionMiniMessage, nameMiniMessage, namespace, key);
        this.effectDurationMillis = effectDurationMillis;
    }

    public InvestigationScannerToolConfig(
            @NotNull GeneratedInvestigationScannerToolConfig config
    ) {
        this(
                config.getDescriptionMiniMessage(),
                config.getNameMiniMessage(),
                config.getNamespace(),
                config.getKey(),
                config.getEffectDurationMillis()
        );
    }



    @Override
    public long getEffectDurationMillis() {
        return effectDurationMillis;
    }
}
