package net.democracycraft.homelandSecurity.internal.data.config.game.tool.item;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.PlayerEffectToolConfig;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

@Configurable(name = "GeneratedHandCuffsConfig")
public class HandCuffsConfig extends ItemToolConfig implements PlayerEffectToolConfig {

    private final double effectDurationMillis;

    @ConfigValue(fieldName = "handcuff-follow-distance", comment = "Distance (in blocks) that a handcuffed player will follow the cuffing player")
    private final int handCuffFollowDistance;

    @ConfigValue(fieldName = "escape-probability-percent", comment = "Probability (0-100) of successfully escaping handcuffs on each attempt")
    private final int escapeProbabilityPercent;

    @ConfigValue(fieldName = "attempt-escape-cooldown-seconds", comment = "Cooldown between escape attempts in seconds")
    private final int attemptEscapeCooldownSeconds;

    public HandCuffsConfig(
            @Nullable String nexoIdentifier,
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key,
            double effectDurationMillis, int handCuffFollowDistance,
            int escapeProbabilityPercent,
            int attemptEscapeCooldownSeconds
    ) {
        super(
                nexoIdentifier,
                itemMaterial,
                itemNameMiniMessage,
                itemLoreMiniMessage,
                enchanted,
                customModelDataComponentStrings,
                namespace,
                key
        );
        this.effectDurationMillis = effectDurationMillis;
        this.handCuffFollowDistance = handCuffFollowDistance;
        this.escapeProbabilityPercent = escapeProbabilityPercent;
        this.attemptEscapeCooldownSeconds = attemptEscapeCooldownSeconds;
    }

    public HandCuffsConfig(@NotNull GeneratedHandCuffsConfig config){
        super(
                config.getNexoIdentifier(),
                config.getItemMaterial(),
                config.getItemNameMiniMessage(),
                config.getItemLoreMiniMessage(),
                config.isEnchanted(),
                config.getCustomModelDataComponentStrings(),
                config.getNamespace(),
                config.getKey()
        );
        this.effectDurationMillis = config.getEffectDurationMillis();
        this.escapeProbabilityPercent = config.getEscapeProbabilityPercent();
        this.attemptEscapeCooldownSeconds = config.getAttemptEscapeCooldownSeconds();
        this.handCuffFollowDistance = config.getHandCuffFollowDistance();
    }

    @Override
    public double getEffectDurationMillis() {
        return effectDurationMillis;
    }

    public int getEscapeProbabilityPercent() {
        return escapeProbabilityPercent;
    }

    public int getAttemptEscapeCooldownSeconds() {
        return attemptEscapeCooldownSeconds;
    }

    public int getHandCuffFollowDistance() {
        return handCuffFollowDistance;
    }
}
