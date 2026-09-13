package net.democracycraft.homelandSecurity.internal.data.config.game.tool.item;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.List;

/**
 * The settings in {@code game-config/tool-configs/handcuffs-config.yml}, as Configurate reads them.
 * {@link HandCuffsConfig} is built from this and is what the plugin uses; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record HandCuffsSettings(
        @Setting("description-mini-message") String descriptionMiniMessage,
        @Setting("name-mini-message") String nameMiniMessage,
        @Setting("namespace") String namespace,
        @Setting("key") String key,
        @Setting("item-material") String itemMaterial,
        @Setting("item-name-mini-message") String itemNameMiniMessage,
        @Setting("item-lore-mini-message") List<String> itemLoreMiniMessage,
        @Setting("enchanted") boolean enchanted,
        @Setting("custom-model-data-component-tags") List<String> customModelDataComponentStrings,
        @Setting("nexo-identifier") String nexoIdentifier,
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
        @Setting("particle") String particle,
        @Setting("particle-period-ticks") int particlePeriodTicks,
        @Setting("cuff-sound") String cuffSound,
        @Setting("cuff-sound-volume") double cuffSoundVolume,
        @Setting("cuff-sound-pitch") double cuffSoundPitch,
        @Setting("uncuff-sound") String uncuffSound,
        @Setting("uncuff-sound-volume") double uncuffSoundVolume,
        @Setting("uncuff-sound-pitch") double uncuffSoundPitch,
        @Setting("slowness-level") int slownessLevel,
        @Setting("cuffed-attacks-allowed") boolean cuffedAttacksAllowed,
        @Setting("cuffed-attack-blocked-minimessage") String cuffedAttackBlockedMiniMessage,
        @Setting("cuffed-actionbar-minimessage") String cuffedActionBarMiniMessage,
        @Setting("escape-success-minimessage") String escapeSuccessMiniMessage,
        @Setting("escape-fail-minimessage") String escapeFailMiniMessage,
        @Setting("escape-cooldown-minimessage") String escapeCooldownMiniMessage,
        @Setting("escape-officer-alert-minimessage") String escapeOfficerAlertMiniMessage,
        @Setting("effect-duration-millis") double effectDurationMillis
) {
}
