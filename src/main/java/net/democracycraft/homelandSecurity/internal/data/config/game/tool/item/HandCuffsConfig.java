package net.democracycraft.homelandSecurity.internal.data.config.game.tool.item;

import net.democracycraft.homelandSecurity.internal.data.config.game.tool.PlayerEffectToolConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.Serial;
import java.util.List;
import java.util.Map;

/**
 * Configuration of the handcuffs: the escort physics, the failsafes and the feedback.
 * <p>
 * The escort is a leash with three zones measured from the officer: inside the slack the cuffed
 * player walks freely, between slack and taut a spring biases them towards the officer without
 * overriding their movement, and beyond taut the pull dominates. Everything here has a floor or a
 * fallback, so a bad value degrades to the default instead of producing a broken leash.
 */
public class HandCuffsConfig extends ItemToolConfig implements PlayerEffectToolConfig {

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

    private final String particle;

    private final int particlePeriodTicks;

    private final String cuffSound;

    private final double cuffSoundVolume;

    private final double cuffSoundPitch;

    private final String uncuffSound;

    private final double uncuffSoundVolume;

    private final double uncuffSoundPitch;

    private final int slownessLevel;

    private final boolean cuffedAttacksAllowed;

    private final String cuffedAttackBlockedMiniMessage;

    private final String cuffedActionBarMiniMessage;

    private final String escapeSuccessMiniMessage;

    private final String escapeFailMiniMessage;

    private final String escapeCooldownMiniMessage;

    private final String escapeOfficerAlertMiniMessage;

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
            int attemptEscapeCooldownSeconds,
            int pullTaskPeriodTicks,
            double tautDistance,
            double springStrength,
            double maxPullSpeed,
            boolean stepAssistDisabled,
            double teleportDistance,
            int stuckTicks,
            @Nullable String particle,
            int particlePeriodTicks,
            @Nullable String cuffSound,
            double cuffSoundVolume,
            double cuffSoundPitch,
            @Nullable String uncuffSound,
            double uncuffSoundVolume,
            double uncuffSoundPitch,
            int slownessLevel,
            boolean cuffedAttacksAllowed,
            @Nullable String cuffedAttackBlockedMiniMessage,
            @Nullable String cuffedActionBarMiniMessage,
            @Nullable String escapeSuccessMiniMessage,
            @Nullable String escapeFailMiniMessage,
            @Nullable String escapeCooldownMiniMessage,
            @Nullable String escapeOfficerAlertMiniMessage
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
                settings.itemMaterial(),
                settings.itemNameMiniMessage(),
                settings.itemLoreMiniMessage(),
                settings.enchanted(),
                settings.customModelDataComponentStrings(),
                settings.namespace(),
                settings.key(),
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
    public double getEffectDurationMillis() {
        return effectDurationMillis;
    }

    /**
     * The chance of one escape attempt succeeding, clamped to 0-100. Zero is a valid policy: cuffs
     * nobody rolls out of.
     */
    public int getEscapeProbabilityPercent() {
        return Math.clamp(escapeProbabilityPercent, 0, 100);
    }

    public @Nullable Component getEscapeSuccessMessage(@NotNull Map<String, String> placeholders) {
        return parseOrNull(escapeSuccessMiniMessage, placeholders);
    }

    public @Nullable Component getEscapeFailMessage(@NotNull Map<String, String> placeholders) {
        return parseOrNull(escapeFailMiniMessage, placeholders);
    }

    public @Nullable Component getEscapeCooldownMessage(@NotNull Map<String, String> placeholders) {
        return parseOrNull(escapeCooldownMiniMessage, placeholders);
    }

    public @Nullable Component getEscapeOfficerAlertMessage(@NotNull Map<String, String> placeholders) {
        return parseOrNull(escapeOfficerAlertMiniMessage, placeholders);
    }

    /**
     * Blank template = null, so call sites fall back to plain text instead of sending silence -
     * an escape roll that answers nothing reads as a broken button.
     */
    private static @Nullable Component parseOrNull(@Nullable String template, @NotNull Map<String, String> placeholders) {
        if (template == null || template.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(template, placeholders);
    }

    public int getAttemptEscapeCooldownSeconds() {
        return attemptEscapeCooldownSeconds;
    }

    public int getHandCuffFollowDistance() {
        return handCuffFollowDistance;
    }

    /**
     * The leash slack in blocks: no force inside it. Same YAML key as always
     * ({@code handcuff-follow-distance}), reinterpreted as the slack length.
     */
    public double getSlackDistance() {
        return handCuffFollowDistance > 0 ? handCuffFollowDistance : DEFAULT_SLACK_DISTANCE;
    }

    public int getPullTaskPeriodTicks() {
        return pullTaskPeriodTicks >= 1 ? pullTaskPeriodTicks : DEFAULT_PULL_PERIOD_TICKS;
    }

    /**
     * Where the leash goes taut, always at least one block beyond the slack - an inverted pair
     * would make the dominant pull start before the gentle one.
     */
    public double getTautDistance() {
        double taut = tautDistance > 0 ? tautDistance : DEFAULT_TAUT_DISTANCE;
        return Math.max(taut, getSlackDistance() + 1.0);
    }

    public double getSpringStrength() {
        return springStrength > 0 ? springStrength : DEFAULT_SPRING_STRENGTH;
    }

    public double getMaxPullSpeed() {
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
    public double getTeleportDistance() {
        double teleport = teleportDistance > 0 ? teleportDistance : DEFAULT_TELEPORT_DISTANCE;
        return Math.max(teleport, getTautDistance() + 1.0);
    }

    public int getStuckTicks() {
        return stuckTicks >= 10 ? stuckTicks : DEFAULT_STUCK_TICKS;
    }

    /**
     * The particle of the leash line, or null when disabled or unknown - a typo costs the line,
     * never the leash.
     */
    public @Nullable Particle getLeashParticle() {
        if (particle == null || particle.isBlank()) {
            return null;
        }
        var namespacedKey = NamespacedKey.fromString(particle.trim());
        return namespacedKey == null ? null : Registry.PARTICLE_TYPE.get(namespacedKey);
    }

    public int getParticlePeriodTicks() {
        return particlePeriodTicks >= 1 ? particlePeriodTicks : DEFAULT_PARTICLE_PERIOD_TICKS;
    }

    public @Nullable Key getCuffSound() {
        return parseSoundKey(cuffSound);
    }

    public float getCuffSoundVolume() {
        return cuffSoundVolume > 0 ? (float) cuffSoundVolume : DEFAULT_SOUND_LEVEL;
    }

    public float getCuffSoundPitch() {
        return cuffSoundPitch > 0 ? (float) cuffSoundPitch : DEFAULT_SOUND_LEVEL;
    }

    public @Nullable Key getUncuffSound() {
        return parseSoundKey(uncuffSound);
    }

    public float getUncuffSoundVolume() {
        return uncuffSoundVolume > 0 ? (float) uncuffSoundVolume : DEFAULT_SOUND_LEVEL;
    }

    public float getUncuffSoundPitch() {
        return uncuffSoundPitch > 0 ? (float) uncuffSoundPitch : DEFAULT_SOUND_LEVEL;
    }

    /**
     * The slowness amplifier to apply, or -1 when none: level semantics in YAML (1 = Slowness I)
     * so that a missing key - which loads as 0 - means off instead of silently applying level one.
     */
    public int getSlownessAmplifier() {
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
     * What the cuffed player is told when a swing is refused, or null when the template is blank.
     */
    public @Nullable Component getCuffedAttackBlockedMessage(@NotNull Map<String, String> placeholders) {
        return parseOrNull(cuffedAttackBlockedMiniMessage, placeholders);
    }

    /**
     * The cuffed player's action bar, or null when the template is blank (disabled).
     */
    public @Nullable Component getCuffedActionBar(@NotNull Map<String, String> placeholders) {
        if (cuffedActionBarMiniMessage == null || cuffedActionBarMiniMessage.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(cuffedActionBarMiniMessage, placeholders);
    }

    private static @Nullable Key parseSoundKey(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Key.key(raw.trim());
        } catch (RuntimeException malformedKey) {
            return null;
        }
    }
}
