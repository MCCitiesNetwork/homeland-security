package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.config.NotNegative;
import com.minecraftcitiesnetwork.homelandsecurity.config.SoundKeys;
import com.minecraftcitiesnetwork.homelandsecurity.config.SoundSettings;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;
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
public record JailingSettings(
        @Setting("max-jail-time-hours") @NotNegative int maxJailTimeHours,
        @Setting("max-jail-time-note") @Required @NotNull String maxJailTimeNote,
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
        @Setting("release-teleport-world") @Required @NotNull String releaseTeleportWorld,
        @Setting("release-teleport-x") double releaseTeleportX,
        @Setting("release-teleport-y") double releaseTeleportY,
        @Setting("release-teleport-z") double releaseTeleportZ,
        @Setting("release-teleport-yaw") double releaseTeleportYaw,
        @Setting("release-teleport-pitch") double releaseTeleportPitch,
        @Setting("fugitive-grace-seconds") int fugitiveGraceSeconds,
        @Setting("fugitive-grace-actionbar-minimessage") @Required @NotNull String fugitiveGraceActionBarMiniMessage,
        @Setting("fugitive-grace-sound-first") @Required @NotNull String fugitiveGraceSoundFirst,
        @Setting("fugitive-grace-sound-second") @Required @NotNull String fugitiveGraceSoundSecond,
        @Setting("fugitive-grace-sound-third") @Required @NotNull String fugitiveGraceSoundThird,
        @Setting("fugitive-grace-final-sound") @Required @NotNull String fugitiveGraceFinalSound,
        @Setting("fugitive-wanted-reason") @Required @NotNull String fugitiveWantedReason,
        @Setting("recapture-on-death-reason") @Required @NotNull String recaptureOnDeathReason,
        @Setting("fugitive-wanted-levels") int fugitiveWantedLevels,
        @Setting("fugitive-wanted-fine") double fugitiveWantedFine,
        @Setting("forfeit-belongings-on-recapture") boolean forfeitBelongingsOnRecapture
) implements SoundSettings {

    /** Lower bound for the serving task period. */
    public static final int MINIMUM_TASK_INTERVAL_SECONDS = 1;

    /** Lower bound for the autosave period, which bounds crash loss. */
    public static final int MINIMUM_AUTOSAVE_INTERVAL_SECONDS = 10;

    public JailingSettings {
        // Blank switches the action bar, a sound and the release point off.
        fugitiveGraceSoundFirst = fugitiveGraceSoundFirst.strip();
        fugitiveGraceSoundSecond = fugitiveGraceSoundSecond.strip();
        fugitiveGraceSoundThird = fugitiveGraceSoundThird.strip();
        fugitiveGraceFinalSound = fugitiveGraceFinalSound.strip();
        releaseTeleportWorld = releaseTeleportWorld.trim();
        sentenceTaskIntervalSeconds = Math.max(MINIMUM_TASK_INTERVAL_SECONDS, sentenceTaskIntervalSeconds);
        sentenceAutosaveIntervalSeconds = Math.max(MINIMUM_AUTOSAVE_INTERVAL_SECONDS, sentenceAutosaveIntervalSeconds);
        fugitiveWantedReason = fugitiveWantedReason.isBlank() ? "Escaped custody" : fugitiveWantedReason.trim();
        recaptureOnDeathReason = recaptureOnDeathReason.isBlank()
                ? "Recaptured after dying at large"
                : recaptureOnDeathReason;
        fugitiveWantedLevels = Math.max(1, fugitiveWantedLevels);
        fugitiveGraceSeconds = Math.max(0, fugitiveGraceSeconds);
    }

    /**
     * What the escape charge is fined, levied when the fugitive is recaptured.
     *
     * @return the fine in cents, never negative
     */
    public long fugitiveWantedFineCents() {
        return Cents.of(fugitiveWantedFine);
    }

    /**
     * The countdown action bar, empty when the template is blank and the bar is disabled.
     */
    public @NotNull Optional<Component> getFugitiveGraceActionBar(@NotNull Map<String, String> placeholders) {
        if (fugitiveGraceActionBarMiniMessage.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(MiniMessageUtil.parseOrPlain(fugitiveGraceActionBarMiniMessage, placeholders));
    }

    /** Whether a sound plays when the grace countdown starts: a key is written and it is a valid one. */
    public boolean playsFugitiveGraceSoundFirst() {
        return isSoundKey(fugitiveGraceSoundFirst);
    }

    /** The sound of {@link #playsFugitiveGraceSoundFirst()}; only valid when that is true. */
    public @NotNull Key fugitiveGraceSoundFirstKey() {
        return Key.key(fugitiveGraceSoundFirst);
    }

    /** Whether a sound plays a third of the way through the countdown: a key is written and it is a valid one. */
    public boolean playsFugitiveGraceSoundSecond() {
        return isSoundKey(fugitiveGraceSoundSecond);
    }

    /** The sound of {@link #playsFugitiveGraceSoundSecond()}; only valid when that is true. */
    public @NotNull Key fugitiveGraceSoundSecondKey() {
        return Key.key(fugitiveGraceSoundSecond);
    }

    /** Whether a sound plays two thirds of the way through the countdown: a key is written and it is a valid one. */
    public boolean playsFugitiveGraceSoundThird() {
        return isSoundKey(fugitiveGraceSoundThird);
    }

    /** The sound of {@link #playsFugitiveGraceSoundThird()}; only valid when that is true. */
    public @NotNull Key fugitiveGraceSoundThirdKey() {
        return Key.key(fugitiveGraceSoundThird);
    }

    /** Whether a sound plays on each of the last seconds of the countdown: a key is written and it is a valid one. */
    public boolean playsFugitiveGraceFinalSound() {
        return isSoundKey(fugitiveGraceFinalSound);
    }

    /** The sound of {@link #playsFugitiveGraceFinalSound()}; only valid when that is true. */
    public @NotNull Key fugitiveGraceFinalSoundKey() {
        return Key.key(fugitiveGraceFinalSound);
    }

    /** A blank value is off, and a malformed key plays nothing rather than something else. */
    private static boolean isSoundKey(@NotNull String raw) {
        return SoundKeys.of(raw).isPresent();
    }

    @Override
    public @NotNull Map<String, String> soundKeys() {
        return SoundSettings.ordered("fugitive-grace-sound-first", fugitiveGraceSoundFirst, "fugitive-grace-sound-second", fugitiveGraceSoundSecond,
                "fugitive-grace-sound-third", fugitiveGraceSoundThird, "fugitive-grace-final-sound", fugitiveGraceFinalSound);
    }

    /**
     * Whether a release point has been configured at all.
     * <p>
     * Distinguishes "the server does not move freed prisoners" from "it wants to but the world is
     * not loaded", which look the same from {@link #releaseTeleportLocation()} and want very
     * different reactions: silence versus a complaint in console.
     *
     * @return true when a world name is set
     */
    public boolean isReleaseTeleportConfigured() {
        return !releaseTeleportWorld.isEmpty();
    }

    /**
     * Gets the point a freed prisoner is sent to.
     * <p>
     * The world is resolved on every call rather than at load: worlds are loaded by other plugins on
     * their own schedule, so one that is missing at startup may well be there by the time somebody
     * is released.
     *
     * @return the release point, empty when none is configured or its world is not loaded
     */
    public @NotNull Optional<Location> releaseTeleportLocation() {
        if (!isReleaseTeleportConfigured()) {
            return Optional.empty();
        }

        World world = Bukkit.getWorld(releaseTeleportWorld);
        if (world == null) {
            return Optional.empty();
        }

        return Optional.of(new Location(world, releaseTeleportX, releaseTeleportY, releaseTeleportZ,
                (float) releaseTeleportYaw, (float) releaseTeleportPitch));
    }

    /** Gets the serving task period in milliseconds. */
    public long sentenceTaskIntervalMillis() {
        return TimeUnit.SECONDS.toMillis(sentenceTaskIntervalSeconds);
    }

    /** Gets the autosave period in milliseconds. */
    public long sentenceAutosaveIntervalMillis() {
        return TimeUnit.SECONDS.toMillis(sentenceAutosaveIntervalSeconds);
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
