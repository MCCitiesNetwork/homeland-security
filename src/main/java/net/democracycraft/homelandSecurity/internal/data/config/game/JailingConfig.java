package net.democracycraft.homelandSecurity.internal.data.config.game;

import net.democracycraft.homelandSecurity.internal.service.Cents;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Configuration for the jail sentence system: serving-task timings and which escape methods are
 * allowed to take a serving player out of jail. The prisoner-facing message templates live in
 * {@code notification-config/jail-notifications-config.yml}.
 * <p>
 * Every {@code exit-jail-via-…} toggle answers "may a serving player leave jail this way?". A
 * missing key reads as {@code false} — blocked — so unset escape vectors fail closed.
 *
 * @param forfeitBelongingsOnRecapture Whether a recaptured fugitive's haul is destroyed rather than dropped where they were caught.
 *        It never joins what the property room is already holding for them either way.
 *
 *        true to destroy it, false to drop it
 * @param confiscateInventoryOnJail Whether a jailing takes the prisoner's belongings, held against that jailing and handed back
 *        when they are freed. A missing key reads as {@code false}, leaving servers that never asked
 *        for this playing as they did.
 * @param jailPropertyStaysInJail Whether what a prisoner produces or drops inside is marked as the prison's, and so cannot be
 *        picked up by anybody else or stored anywhere the outside can reach. A missing key reads as
 *        {@code false}: nothing is marked that the enforcement side was never asked to police.
 */
@ConfigSerializable
public record JailingConfig(
        @Setting("sentence-task-interval-seconds") int sentenceTaskIntervalSeconds,
        @Setting("sentence-autosave-interval-seconds") int sentenceAutosaveIntervalSeconds,
        @Setting("return-to-jail-on-respawn") boolean returnToJailOnRespawn,
        @Setting("confiscate-inventory-on-jail") boolean confiscateInventoryOnJail,
        @Setting("jail-property-stays-in-jail") boolean jailPropertyStaysInJail,
        @Setting("exit-jail-via-command-teleport") boolean exitJailViaCommandTeleport,
        @Setting("exit-jail-via-plugin-teleport") boolean exitJailViaPluginTeleport,
        @Setting("exit-jail-via-ender-pearl") boolean exitJailViaEnderPearl,
        @Setting("exit-jail-via-chorus-fruit") boolean exitJailViaChorusFruit,
        @Setting("exit-jail-via-nether-portal") boolean exitJailViaNetherPortal,
        @Setting("exit-jail-via-end-portal") boolean exitJailViaEndPortal,
        @Setting("exit-jail-via-end-gateway") boolean exitJailViaEndGateway,
        @Setting("exit-jail-via-spectate") boolean exitJailViaSpectate,
        @Setting("exit-jail-via-dismount") boolean exitJailViaDismount,
        @Setting("exit-jail-via-exit-bed") boolean exitJailViaExitBed,
        @Setting("exit-jail-via-unknown") boolean exitJailViaUnknown,
        @Setting("release-teleport-world") String releaseTeleportWorld,
        @Setting("release-teleport-x") double releaseTeleportX,
        @Setting("release-teleport-y") double releaseTeleportY,
        @Setting("release-teleport-z") double releaseTeleportZ,
        @Setting("release-teleport-yaw") double releaseTeleportYaw,
        @Setting("release-teleport-pitch") double releaseTeleportPitch,
        @Setting("fugitive-grace-seconds") int fugitiveGraceSeconds,
        @Setting("fugitive-grace-actionbar-minimessage") String fugitiveGraceActionBarMiniMessage,
        @Setting("fugitive-grace-sound-first") String fugitiveGraceSoundFirst,
        @Setting("fugitive-grace-sound-second") String fugitiveGraceSoundSecond,
        @Setting("fugitive-grace-sound-third") String fugitiveGraceSoundThird,
        @Setting("fugitive-grace-final-sound") String fugitiveGraceFinalSound,
        @Setting("fugitive-wanted-reason") String fugitiveWantedReason,
        @Setting("recapture-on-death-reason") String recaptureOnDeathReason,
        @Setting("fugitive-wanted-levels") int fugitiveWantedLevels,
        @Setting("fugitive-wanted-fine") double fugitiveWantedFine,
        @Setting("forfeit-belongings-on-recapture") boolean forfeitBelongingsOnRecapture
) {

    /** Lower bound for the serving task period. */
    public static final int MINIMUM_TASK_INTERVAL_SECONDS = 1;

    /** Lower bound for the autosave period, which bounds crash loss. */
    public static final int MINIMUM_AUTOSAVE_INTERVAL_SECONDS = 10;

    /**
     * Reason filed on the wanted charge the moment a prisoner is flagged fugitive. A blank key
     * falls back to a plain default so the charge is never filed without words.
     */
    public @NotNull String getFugitiveWantedReason() {
        return fugitiveWantedReason == null || fugitiveWantedReason.isBlank()
                ? "Escaped custody"
                : fugitiveWantedReason.trim();
    }

    /**
     * How wanted an escape makes a prisoner. The escape's cost in time is not read from here - it
     * is the time they spend at large, added to the sentence they ran from when they are caught.
     *
     * @return wanted levels filed on escape, never less than one
     */
    public @NotNull String getRecaptureOnDeathReason() {
        return recaptureOnDeathReason == null || recaptureOnDeathReason.isBlank()
                ? "Recaptured after dying at large"
                : recaptureOnDeathReason;
    }

    /**
     * How wanted an escape makes a prisoner. The escape's cost in time is not read from here - it
     * is the time they spend at large, added to the sentence they ran from when they are caught.
     *
     * @return wanted levels filed on escape, never less than one
     */
    public int getFugitiveWantedLevels() {
        return Math.max(1, fugitiveWantedLevels);
    }

    /**
     * What the escape charge is fined, levied when the fugitive is recaptured.
     *
     * @return the fine in cents, never negative
     */
    public long getFugitiveWantedFineCents() {
        return Cents.of(fugitiveWantedFine);
    }

    /**
     * Seconds a serving prisoner may stand outside their jail before the fugitive flag lands.
     * Zero means the flag is instant, preserving the pre-countdown behavior of an unfilled key.
     */
    public int getFugitiveGraceSeconds() {
        return Math.max(0, fugitiveGraceSeconds);
    }

    /**
     * The countdown action bar, or null when the template is blank and the bar is disabled.
     */
    public @Nullable Component getFugitiveGraceActionBar(@NotNull Map<String, String> placeholders) {
        if (fugitiveGraceActionBarMiniMessage == null || fugitiveGraceActionBarMiniMessage.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(fugitiveGraceActionBarMiniMessage, placeholders);
    }

    public @Nullable Key getFugitiveGraceSoundFirst() {
        return parseSoundKey(fugitiveGraceSoundFirst);
    }

    public @Nullable Key getFugitiveGraceSoundSecond() {
        return parseSoundKey(fugitiveGraceSoundSecond);
    }

    public @Nullable Key getFugitiveGraceSoundThird() {
        return parseSoundKey(fugitiveGraceSoundThird);
    }

    public @Nullable Key getFugitiveGraceFinalSound() {
        return parseSoundKey(fugitiveGraceFinalSound);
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

    /**
     * Whether a release point has been configured at all.
     * <p>
     * Distinguishes "the server does not move freed prisoners" from "it wants to but the world is
     * not loaded", which look the same from {@link #getReleaseTeleportLocation()} and want very
     * different reactions: silence versus a complaint in console.
     *
     * @return true when a world name is set
     */
    public boolean isReleaseTeleportConfigured() {
        return releaseTeleportWorld != null && !releaseTeleportWorld.isBlank();
    }

    /**
     * Gets the point a freed prisoner is sent to.
     * <p>
     * The world is resolved on every call rather than at load: worlds are loaded by other plugins on
     * their own schedule, so one that is missing at startup may well be there by the time somebody
     * is released.
     *
     * @return the release point, or null when none is configured or its world is not loaded
     */
    public @Nullable Location getReleaseTeleportLocation() {
        if (!isReleaseTeleportConfigured()) {
            return null;
        }

        World world = Bukkit.getWorld(releaseTeleportWorld.trim());
        if (world == null) {
            return null;
        }

        return new Location(world, releaseTeleportX, releaseTeleportY, releaseTeleportZ,
                (float) releaseTeleportYaw, (float) releaseTeleportPitch);
    }

    /**
     * Gets the configured world name, for reporting a release point that cannot be resolved.
     */
    public @NotNull String getReleaseTeleportWorldName() {
        return releaseTeleportWorld == null ? "" : releaseTeleportWorld.trim();
    }

    /**
     * Gets the serving task period in milliseconds, floored so an unset config value cannot
     * produce a runaway task.
     */
    public long getSentenceTaskIntervalMillis() {
        return TimeUnit.SECONDS.toMillis(Math.max(MINIMUM_TASK_INTERVAL_SECONDS, sentenceTaskIntervalSeconds));
    }

    /**
     * Gets the autosave period in milliseconds, floored to keep the crash-loss bound sane.
     */
    public long getSentenceAutosaveIntervalMillis() {
        return TimeUnit.SECONDS.toMillis(Math.max(MINIMUM_AUTOSAVE_INTERVAL_SECONDS, sentenceAutosaveIntervalSeconds));
    }

    /**
     * Whether a serving prisoner is allowed to leave jail through a teleport of the given cause.
     * <p>
     * Causes without an explicit toggle (future Paper additions) are refused, so new engine escape
     * vectors fail closed until a key is added for them.
     *
     * @param cause the teleport cause to check
     * @return true if this escape method is allowed by config
     */
    public boolean isExitAllowed(@NotNull PlayerTeleportEvent.TeleportCause cause) {
        return switch (cause) {
            case COMMAND -> exitJailViaCommandTeleport;
            case PLUGIN -> exitJailViaPluginTeleport;
            case ENDER_PEARL -> exitJailViaEnderPearl;
            case CONSUMABLE_EFFECT -> exitJailViaChorusFruit; // chorus fruit and future teleport consumables
            case NETHER_PORTAL -> exitJailViaNetherPortal;
            case END_PORTAL -> exitJailViaEndPortal;
            case END_GATEWAY -> exitJailViaEndGateway;
            case SPECTATE -> exitJailViaSpectate;
            case DISMOUNT -> exitJailViaDismount;
            case EXIT_BED -> exitJailViaExitBed;
            case UNKNOWN -> exitJailViaUnknown;
            default -> false;
        };
    }

    /**
     * Whether the given cause has its own config toggle. Used to log unmapped (future) causes once.
     */
    public boolean hasToggleFor(@NotNull PlayerTeleportEvent.TeleportCause cause) {
        return switch (cause) {
            case COMMAND, PLUGIN, ENDER_PEARL, CONSUMABLE_EFFECT, NETHER_PORTAL, END_PORTAL,
                 END_GATEWAY, SPECTATE, DISMOUNT, EXIT_BED, UNKNOWN -> true;
            default -> false;
        };
    }

}
