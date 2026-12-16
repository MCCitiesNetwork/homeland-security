package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.config.SoundKeys;
import com.minecraftcitiesnetwork.homelandsecurity.tool.PlayerEffectToolConfig;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.List;
import java.util.Optional;
import java.util.Map;

/**
 * Configuration of the handcuffs: the escort physics, the failsafes and the feedback.
 * <p>
 * The escort is a leash with three zones measured from the officer: inside the slack the cuffed
 * player walks freely, between slack and taut a spring biases them towards the officer without
 * overriding their movement, and beyond taut the pull dominates. Everything here has a floor or a
 * fallback, so a bad value degrades to the default instead of producing a broken leash.
 */
public final class HandCuffsConfig extends ItemToolConfig implements PlayerEffectToolConfig {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final int DEFAULT_PULL_PERIOD_TICKS = 1;
    private static final double DEFAULT_SLACK_DISTANCE = 2.5;
    private static final double DEFAULT_TAUT_DISTANCE = 6.0;
    private static final double DEFAULT_SPRING_STRENGTH = 0.05;
    private static final double DEFAULT_MAX_PULL_SPEED = 0.9;
    private static final double DEFAULT_TELEPORT_DISTANCE = 10.0;
    private static final int DEFAULT_STUCK_TICKS = 30;
    private static final int DEFAULT_PARTICLE_PERIOD_TICKS = 5;
    private static final float DEFAULT_SOUND_LEVEL = 1.0f;

    private final double effectDurationMillis;

    private final int handCuffFollowDistance;

    private final int escapeProbabilityPercent;

    private final int attemptEscapeCooldownSeconds;

    private final int pullTaskPeriodTicks;

    private final double tautDistance;

    private final double springStrength;

    private final double maxPullSpeed;

    private final boolean stepAssistDisabled;

    private final double teleportDistance;

    private final int stuckTicks;

    private final @NotNull String particle;

    private final int particlePeriodTicks;

    private final @NotNull String cuffSound;

    private final double cuffSoundVolume;

    private final double cuffSoundPitch;

    private final @NotNull String uncuffSound;

    private final double uncuffSoundVolume;

    private final double uncuffSoundPitch;

    private final int slownessLevel;

    private final boolean cuffedAttacksAllowed;

    private final @NotNull String cuffedAttackBlockedMiniMessage;

    private final @NotNull String cuffedActionBarMiniMessage;

    private final @NotNull String escapeSuccessMiniMessage;

    private final @NotNull String escapeFailMiniMessage;

    private final @NotNull String escapeCooldownMiniMessage;

    private final @NotNull String escapeOfficerAlertMiniMessage;

    public HandCuffsConfig(
            @NotNull String nexoIdentifier,
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key,
            @NotNull String nameMiniMessage,
            @NotNull String descriptionMiniMessage,
            double effectDurationMillis, int handCuffFollowDistance,
            int escapeProbabilityPercent,
            int attemptEscapeCooldownSeconds,
            int pullTaskPeriodTicks,
            double tautDistance,
            double springStrength,
            double maxPullSpeed,
            boolean stepAssistDisabled,
            double teleportDistance,
            int stuckTicks,
            @NotNull String particle,
            int particlePeriodTicks,
            @NotNull String cuffSound,
            double cuffSoundVolume,
            double cuffSoundPitch,
            @NotNull String uncuffSound,
            double uncuffSoundVolume,
            double uncuffSoundPitch,
            int slownessLevel,
            boolean cuffedAttacksAllowed,
            @NotNull String cuffedAttackBlockedMiniMessage,
            @NotNull String cuffedActionBarMiniMessage,
            @NotNull String escapeSuccessMiniMessage,
            @NotNull String escapeFailMiniMessage,
            @NotNull String escapeCooldownMiniMessage,
            @NotNull String escapeOfficerAlertMiniMessage
    ) {
        super(
                nexoIdentifier,
                itemMaterial,
                itemNameMiniMessage,
                itemLoreMiniMessage,
                enchanted,
                customModelDataComponentStrings,
                namespace,
                key,
                nameMiniMessage,
                descriptionMiniMessage
        );
        this.effectDurationMillis = effectDurationMillis;
        this.handCuffFollowDistance = handCuffFollowDistance;
        this.escapeProbabilityPercent = escapeProbabilityPercent;
        this.attemptEscapeCooldownSeconds = attemptEscapeCooldownSeconds;
        this.pullTaskPeriodTicks = pullTaskPeriodTicks;
        this.tautDistance = tautDistance;
        this.springStrength = springStrength;
        this.maxPullSpeed = maxPullSpeed;
        this.stepAssistDisabled = stepAssistDisabled;
        this.teleportDistance = teleportDistance;
        this.stuckTicks = stuckTicks;
        this.particle = particle;
        this.particlePeriodTicks = particlePeriodTicks;
        this.cuffSound = cuffSound;
        this.cuffSoundVolume = cuffSoundVolume;
        this.cuffSoundPitch = cuffSoundPitch;
        this.uncuffSound = uncuffSound;
        this.uncuffSoundVolume = uncuffSoundVolume;
        this.uncuffSoundPitch = uncuffSoundPitch;
        this.slownessLevel = slownessLevel;
        this.cuffedAttacksAllowed = cuffedAttacksAllowed;
        this.cuffedAttackBlockedMiniMessage = cuffedAttackBlockedMiniMessage;
        this.cuffedActionBarMiniMessage = cuffedActionBarMiniMessage;
        this.escapeSuccessMiniMessage = escapeSuccessMiniMessage;
        this.escapeFailMiniMessage = escapeFailMiniMessage;
        this.escapeCooldownMiniMessage = escapeCooldownMiniMessage;
        this.escapeOfficerAlertMiniMessage = escapeOfficerAlertMiniMessage;
    }

    public HandCuffsConfig(@NotNull HandCuffsSettings settings){
        this(
                settings.nexoIdentifier(),
                DrivenItemDtoImp.presentUnlessNexo(settings::itemMaterial, settings::nexoIdentifier, "item-material",
                        settings.namespace(), settings.key()),
                DrivenItemDtoImp.presentUnlessNexo(settings::itemNameMiniMessage, settings::nexoIdentifier, "item-name-mini-message",
                        settings.namespace(), settings.key()),
                settings.itemLoreMiniMessage(),
                settings.enchanted(),
                settings.customModelDataComponentStrings(),
                settings.namespace(),
                settings.key(),
                settings.nameMiniMessage(),
                settings.descriptionMiniMessage(),
                settings.effectDurationMillis(),
                settings.handCuffFollowDistance(),
                settings.escapeProbabilityPercent(),
                settings.attemptEscapeCooldownSeconds(),
                settings.pullTaskPeriodTicks(),
                settings.tautDistance(),
                settings.springStrength(),
                settings.maxPullSpeed(),
                settings.stepAssistDisabled(),
                settings.teleportDistance(),
                settings.stuckTicks(),
                settings.particle(),
                settings.particlePeriodTicks(),
                settings.cuffSound(),
                settings.cuffSoundVolume(),
                settings.cuffSoundPitch(),
                settings.uncuffSound(),
                settings.uncuffSoundVolume(),
                settings.uncuffSoundPitch(),
                settings.slownessLevel(),
                settings.cuffedAttacksAllowed(),
                settings.cuffedAttackBlockedMiniMessage(),
                settings.cuffedActionBarMiniMessage(),
                settings.escapeSuccessMiniMessage(),
                settings.escapeFailMiniMessage(),
                settings.escapeCooldownMiniMessage(),
                settings.escapeOfficerAlertMiniMessage()
        );
    }

    @Override
    public double effectDurationMillis() {
        return effectDurationMillis;
    }

    /**
     * The chance of one escape attempt succeeding, clamped to 0-100. Zero is a valid policy: cuffs
     * nobody rolls out of.
     */
    public int escapeProbabilityPercent() {
        return Math.clamp(escapeProbabilityPercent, 0, 100);
    }

    public @NotNull Optional<Component> getEscapeSuccessMessage(@NotNull Map<String, String> placeholders) {
        return parse(escapeSuccessMiniMessage, placeholders);
    }

    public @NotNull Optional<Component> getEscapeFailMessage(@NotNull Map<String, String> placeholders) {
        return parse(escapeFailMiniMessage, placeholders);
    }

    public @NotNull Optional<Component> getEscapeCooldownMessage(@NotNull Map<String, String> placeholders) {
        return parse(escapeCooldownMiniMessage, placeholders);
    }

    public @NotNull Optional<Component> getEscapeOfficerAlertMessage(@NotNull Map<String, String> placeholders) {
        return parse(escapeOfficerAlertMiniMessage, placeholders);
    }

    /**
     * Blank template = empty, so call sites fall back to plain text instead of sending silence -
     * an escape roll that answers nothing reads as a broken button.
     */
    private static @NotNull Optional<Component> parse(@NotNull String template, @NotNull Map<String, String> placeholders) {
        if (template.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(MiniMessageUtil.parseOrPlain(template, placeholders));
    }

    public int attemptEscapeCooldownSeconds() {
        return attemptEscapeCooldownSeconds;
    }

    public int handCuffFollowDistance() {
        return handCuffFollowDistance;
    }

    /**
     * The leash slack in blocks: no force inside it. Same YAML key as always
     * ({@code handcuff-follow-distance}), reinterpreted as the slack length.
     */
    public double slackDistance() {
        return handCuffFollowDistance > 0 ? handCuffFollowDistance : DEFAULT_SLACK_DISTANCE;
    }

    public int pullTaskPeriodTicks() {
        return pullTaskPeriodTicks >= 1 ? pullTaskPeriodTicks : DEFAULT_PULL_PERIOD_TICKS;
    }

    /**
     * Where the leash goes taut, always at least one block beyond the slack - an inverted pair
     * would make the dominant pull start before the gentle one.
     */
    public double tautDistance() {
        double taut = tautDistance > 0 ? tautDistance : DEFAULT_TAUT_DISTANCE;
        return Math.max(taut, slackDistance() + 1.0);
    }

    public double springStrength() {
        return springStrength > 0 ? springStrength : DEFAULT_SPRING_STRENGTH;
    }

    public double maxPullSpeed() {
        return maxPullSpeed > 0 ? maxPullSpeed : DEFAULT_MAX_PULL_SPEED;
    }

    /**
     * Whether the automatic hop over full blocks is on. Configured through its off switch, so a
     * missing key - which loads as false - keeps the assist.
     */
    public boolean isStepAssistEnabled() {
        return !stepAssistDisabled;
    }

    /**
     * The snapping distance, always past taut - teleporting before the leash even dominates would
     * make the strongest zone unreachable.
     */
    public double teleportDistance() {
        double teleport = teleportDistance > 0 ? teleportDistance : DEFAULT_TELEPORT_DISTANCE;
        return Math.max(teleport, tautDistance() + 1.0);
    }

    public int stuckTicks() {
        return stuckTicks >= 10 ? stuckTicks : DEFAULT_STUCK_TICKS;
    }

    /**
     * The particle of the leash line, empty when disabled or unknown - a typo costs the line,
     * never the leash.
     */
    public @NotNull Optional<Particle> leashParticle() {
        if (particle.isBlank()) {
            return Optional.empty();
        }
        var namespacedKey = NamespacedKey.fromString(particle.trim());
        return namespacedKey == null ? Optional.empty() : Optional.ofNullable(Registry.PARTICLE_TYPE.get(namespacedKey));
    }

    public int particlePeriodTicks() {
        return particlePeriodTicks >= 1 ? particlePeriodTicks : DEFAULT_PARTICLE_PERIOD_TICKS;
    }

    public @NotNull Optional<Key> cuffSound() {
        return SoundKeys.of(cuffSound);
    }

    public float cuffSoundVolume() {
        return cuffSoundVolume > 0 ? (float) cuffSoundVolume : DEFAULT_SOUND_LEVEL;
    }

    public float cuffSoundPitch() {
        return cuffSoundPitch > 0 ? (float) cuffSoundPitch : DEFAULT_SOUND_LEVEL;
    }

    public @NotNull Optional<Key> uncuffSound() {
        return SoundKeys.of(uncuffSound);
    }

    public float uncuffSoundVolume() {
        return uncuffSoundVolume > 0 ? (float) uncuffSoundVolume : DEFAULT_SOUND_LEVEL;
    }

    public float uncuffSoundPitch() {
        return uncuffSoundPitch > 0 ? (float) uncuffSoundPitch : DEFAULT_SOUND_LEVEL;
    }

    /**
     * The slowness amplifier to apply, or -1 when none: level semantics in YAML (1 = Slowness I)
     * so that a missing key - which loads as 0 - means off instead of silently applying level one.
     */
    public int slownessAmplifier() {
        return slownessLevel > 0 ? slownessLevel - 1 : -1;
    }

    /**
     * Whether a cuffed player's attacks are refused.
     * <p>
     * Configured through its opt-out, so a missing key - which loads as false - blocks. That is
     * the way round every default-on switch here is written: the loader leaves an absent boolean
     * at false, so the safe policy has to be the one false spells.
     */
    public boolean isCuffedAttackBlocked() {
        return !cuffedAttacksAllowed;
    }

    /**
     * What the cuffed player is told when a swing is refused, empty when the template is blank.
     */
    public @NotNull Optional<Component> getCuffedAttackBlockedMessage(@NotNull Map<String, String> placeholders) {
        return parse(cuffedAttackBlockedMiniMessage, placeholders);
    }

    /**
     * The cuffed player's action bar, empty when the template is blank (disabled).
     */
    public @NotNull Optional<Component> getCuffedActionBar(@NotNull Map<String, String> placeholders) {
        if (cuffedActionBarMiniMessage.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(MiniMessageUtil.parseOrPlain(cuffedActionBarMiniMessage, placeholders));
    }
}
