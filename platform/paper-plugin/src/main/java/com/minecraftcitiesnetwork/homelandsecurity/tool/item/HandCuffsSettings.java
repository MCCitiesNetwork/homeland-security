package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import java.util.Map;
import com.minecraftcitiesnetwork.homelandsecurity.config.ParticleNames;
import com.minecraftcitiesnetwork.homelandsecurity.config.SoundSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.List;

/**
 * The settings in {@code game-config/tool-configs/handcuffs-config.yml}, as Configurate reads them.
 * {@link HandCuffsConfig} is built from this and is what the plugin uses; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record HandCuffsSettings(
        @Setting("description-mini-message") @Required @NotNull String descriptionMiniMessage,
        @Setting("name-mini-message") @Required @NotNull String nameMiniMessage,
        @Setting("namespace") @Required @NotNull String namespace,
        @Setting("key") @Required @NotNull String key,
        @Setting("item-material") @Required @NotNull String itemMaterial,
        @Setting("item-name-mini-message") @Required @NotNull String itemNameMiniMessage,
        @Setting("item-lore-mini-message") @Required @NotNull List<String> itemLoreMiniMessage,
        @Setting("enchanted") boolean enchanted,
        @Setting("custom-model-data-component-tags") @Required @NotNull List<String> customModelDataComponentStrings,
        @Setting("nexo-identifier") @Required @NotNull String nexoIdentifier,
        @Setting("handcuff-follow-distance") int handCuffFollowDistance,
        @Setting("escape-probability-percent") int escapeProbabilityPercent,
        @Setting("attempt-escape-cooldown-seconds") int attemptEscapeCooldownSeconds,
        @Setting("pull-task-period-ticks") int pullTaskPeriodTicks,
        @Setting("taut-distance") double tautDistance,
        @Setting("spring-strength") double springStrength,
        @Setting("max-pull-speed") double maxPullSpeed,
        @Setting("step-assist-disabled") boolean stepAssistDisabled,
        @Setting("teleport-distance") double teleportDistance,
        @Setting("stuck-ticks") int stuckTicks,
        @Setting("particle") @Required @NotNull String particle,
        @Setting("particle-period-ticks") int particlePeriodTicks,
        @Setting("cuff-sound") @Required @NotNull String cuffSound,
        @Setting("cuff-sound-volume") double cuffSoundVolume,
        @Setting("cuff-sound-pitch") double cuffSoundPitch,
        @Setting("uncuff-sound") @Required @NotNull String uncuffSound,
        @Setting("uncuff-sound-volume") double uncuffSoundVolume,
        @Setting("uncuff-sound-pitch") double uncuffSoundPitch,
        @Setting("slowness-level") int slownessLevel,
        @Setting("cuffed-attacks-allowed") boolean cuffedAttacksAllowed,
        @Setting("cuffed-attack-blocked-minimessage") @Required @NotNull String cuffedAttackBlockedMiniMessage,
        @Setting("cuffed-actionbar-minimessage") @Required @NotNull String cuffedActionBarMiniMessage,
        @Setting("escape-success-minimessage") @Required @NotNull String escapeSuccessMiniMessage,
        @Setting("escape-fail-minimessage") @Required @NotNull String escapeFailMiniMessage,
        @Setting("escape-cooldown-minimessage") @Required @NotNull String escapeCooldownMiniMessage,
        @Setting("escape-officer-alert-minimessage") @Required @NotNull String escapeOfficerAlertMiniMessage,
        @Setting("effect-duration-millis") double effectDurationMillis
) implements SoundSettings, ParticleNames.Settings {

    @Override
    public @NotNull Map<String, String> soundKeys() {
        return SoundSettings.ordered("cuff-sound", cuffSound, "uncuff-sound", uncuffSound);
    }

    @Override
    public @NotNull Map<String, String> particleNames() {
        return Map.of("particle", particle);
    }
}
