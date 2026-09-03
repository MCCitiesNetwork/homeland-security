package net.democracycraft.homelandSecurity.internal.data.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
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
 */
@Configurable(name = "GeneratedJailingConfig")
public class JailingConfig {

    /** Lower bound for the serving task period. */
    public static final int MINIMUM_TASK_INTERVAL_SECONDS = 1;

    /** Lower bound for the autosave period, which bounds crash loss. */
    public static final int MINIMUM_AUTOSAVE_INTERVAL_SECONDS = 10;

    @ConfigValue(fieldName = "sentence-task-interval-seconds", comment = "Seconds between serving-task runs that advance online prisoners' sentences (floored to 1)")
    private final int sentenceTaskIntervalSeconds;

    @ConfigValue(fieldName = "sentence-autosave-interval-seconds", comment = "Seconds between periodic sentence saves; bounds how much served time a crash can lose (floored to 10)")
    private final int sentenceAutosaveIntervalSeconds;

    @ConfigValue(fieldName = "return-to-jail-on-respawn", comment = "Whether a serving prisoner who dies respawns back at their jail instead of escaping via death")
    private final boolean returnToJailOnRespawn;

    @ConfigValue(fieldName = "confiscate-inventory-on-jail", comment = "Whether jailing takes what the prisoner is carrying, holding it against that jailing until they are freed. Off leaves prisoners their belongings.")
    private final boolean confiscateInventoryOnJail;

    @ConfigValue(fieldName = "jail-property-stays-in-jail", comment = "Whether what a prisoner mines or drops inside is marked as prison property: only they can pick it back up, and it cannot be put in a container outside the prison or in an ender chest. Off lets prisoners hand their haul to somebody on the outside.")
    private final boolean jailPropertyStaysInJail;

    @ConfigValue(fieldName = "exit-jail-via-command-teleport", comment = "Allow leaving jail through command teleports (/tp, /spawn, ...) while serving")
    private final boolean exitJailViaCommandTeleport;

    @ConfigValue(fieldName = "exit-jail-via-plugin-teleport", comment = "Allow leaving jail through plugin-initiated teleports while serving")
    private final boolean exitJailViaPluginTeleport;

    @ConfigValue(fieldName = "exit-jail-via-ender-pearl", comment = "Allow leaving jail with ender pearls while serving")
    private final boolean exitJailViaEnderPearl;

    @ConfigValue(fieldName = "exit-jail-via-chorus-fruit", comment = "Allow leaving jail via consumable teleports (chorus fruit) while serving")
    private final boolean exitJailViaChorusFruit;

    @ConfigValue(fieldName = "exit-jail-via-nether-portal", comment = "Allow leaving jail through nether portals while serving")
    private final boolean exitJailViaNetherPortal;

    @ConfigValue(fieldName = "exit-jail-via-end-portal", comment = "Allow leaving jail through end portals while serving")
    private final boolean exitJailViaEndPortal;

    @ConfigValue(fieldName = "exit-jail-via-end-gateway", comment = "Allow leaving jail through end gateways while serving")
    private final boolean exitJailViaEndGateway;

    @ConfigValue(fieldName = "exit-jail-via-spectate", comment = "Allow leaving jail through spectator teleports while serving")
    private final boolean exitJailViaSpectate;

    @ConfigValue(fieldName = "exit-jail-via-dismount", comment = "Allow leaving jail through dismount teleports while serving")
    private final boolean exitJailViaDismount;

    @ConfigValue(fieldName = "exit-jail-via-exit-bed", comment = "Allow leaving jail through bed-exit teleports while serving")
    private final boolean exitJailViaExitBed;

    @ConfigValue(fieldName = "exit-jail-via-unknown", comment = "Allow leaving jail through teleports of unknown cause while serving")
    private final boolean exitJailViaUnknown;

    @ConfigValue(fieldName = "release-teleport-world", comment = "World a freed prisoner is sent to, however their sentence ended (served, bailed, mined down, released by staff). Leave empty to leave them where they are.")
    private final String releaseTeleportWorld;

    @ConfigValue(fieldName = "release-teleport-x", comment = "X of the release point.")
    private final double releaseTeleportX;

    @ConfigValue(fieldName = "release-teleport-y", comment = "Y of the release point.")
    private final double releaseTeleportY;

    @ConfigValue(fieldName = "release-teleport-z", comment = "Z of the release point.")
    private final double releaseTeleportZ;

    @ConfigValue(fieldName = "release-teleport-yaw", comment = "Direction the freed prisoner faces, in degrees.")
    private final double releaseTeleportYaw;

    @ConfigValue(fieldName = "release-teleport-pitch", comment = "Vertical angle the freed prisoner looks at, in degrees.")
    private final double releaseTeleportPitch;

    @ConfigValue(fieldName = "fugitive-grace-seconds", comment = "Seconds a serving prisoner may stand outside their jail before being flagged fugitive. 0 or missing flags instantly, walking back inside in time cancels the countdown.")
    private final int fugitiveGraceSeconds;

    @ConfigValue(fieldName = "fugitive-grace-actionbar-minimessage", comment = "Action bar shown each second of the grace countdown. Placeholders: %seconds%, %total%. Leave empty for none.")
    private final String fugitiveGraceActionBarMiniMessage;

    @ConfigValue(fieldName = "fugitive-grace-sound-first", comment = "Sound key played when the grace countdown starts, e.g. minecraft:block.note_block.pling. Leave empty for none.")
    private final String fugitiveGraceSoundFirst;

    @ConfigValue(fieldName = "fugitive-grace-sound-second", comment = "Sound key played a third of the way through the grace countdown. Leave empty for none.")
    private final String fugitiveGraceSoundSecond;

    @ConfigValue(fieldName = "fugitive-grace-sound-third", comment = "Sound key played two thirds of the way through the grace countdown. Leave empty for none.")
    private final String fugitiveGraceSoundThird;

    @ConfigValue(fieldName = "fugitive-grace-final-sound", comment = "Sound key played on each of the last 5 seconds of the grace countdown. Leave empty for none.")
    private final String fugitiveGraceFinalSound;

    @ConfigValue(fieldName = "fugitive-wanted-reason", comment = "Reason written on the wanted charge filed the moment a prisoner is flagged fugitive. Leave empty for a plain default.")
    private final String fugitiveWantedReason;

    @ConfigValue(fieldName = "fugitive-wanted-sentence-multiplier", comment = "Decimal multiplier applied to the sentence a prisoner escapes from: 1.5 adds half again to the time they still owed, 1.0 adds nothing. The extra time goes onto the sentence itself, so a recapture resumes that sentence rather than starting a new one.")
    private final double fugitiveWantedSentenceMultiplier;

    @ConfigValue(fieldName = "recapture-on-death-reason", comment = "Reason written onto the record when a fugitive is recaptured by dying at large rather than being brought in by an officer. Shown as it is on the jail history screen. Leave empty for a plain default.")
    private final String recaptureOnDeathReason;

    @ConfigValue(fieldName = "fugitive-wanted-levels", comment = "Wanted levels filed against a prisoner the moment they are flagged fugitive. This only decides how wanted the escape makes them - the time it costs is separate, see fugitive-wanted-sentence-multiplier. Floored to 1.")
    private final int fugitiveWantedLevels;

    @ConfigValue(fieldName = "forfeit-belongings-on-recapture", comment = "Whether what a recaptured fugitive is carrying is destroyed. Either way it does not go into the cell with them: false drops it where they were caught instead. It is never added to what the property room already holds for them - one jailing holds one set of belongings, and merging two is how a prisoner loses half of what they own.")
    private final boolean forfeitBelongingsOnRecapture;

    public JailingConfig(
            int sentenceTaskIntervalSeconds,
            int sentenceAutosaveIntervalSeconds,
            boolean returnToJailOnRespawn,
            boolean confiscateInventoryOnJail,
            boolean jailPropertyStaysInJail,
            boolean exitJailViaCommandTeleport,
            boolean exitJailViaPluginTeleport,
            boolean exitJailViaEnderPearl,
            boolean exitJailViaChorusFruit,
            boolean exitJailViaNetherPortal,
            boolean exitJailViaEndPortal,
            boolean exitJailViaEndGateway,
            boolean exitJailViaSpectate,
            boolean exitJailViaDismount,
            boolean exitJailViaExitBed,
            boolean exitJailViaUnknown,
            @Nullable String releaseTeleportWorld,
            double releaseTeleportX,
            double releaseTeleportY,
            double releaseTeleportZ,
            double releaseTeleportYaw,
            double releaseTeleportPitch,
            int fugitiveGraceSeconds,
            @Nullable String fugitiveGraceActionBarMiniMessage,
            @Nullable String fugitiveGraceSoundFirst,
            @Nullable String fugitiveGraceSoundSecond,
            @Nullable String fugitiveGraceSoundThird,
            @Nullable String fugitiveGraceFinalSound,
            @Nullable String fugitiveWantedReason,
            double fugitiveWantedSentenceMultiplier,
            @Nullable String recaptureOnDeathReason,
            int fugitiveWantedLevels,
            boolean forfeitBelongingsOnRecapture
    ) {
        this.sentenceTaskIntervalSeconds = sentenceTaskIntervalSeconds;
        this.sentenceAutosaveIntervalSeconds = sentenceAutosaveIntervalSeconds;
        this.returnToJailOnRespawn = returnToJailOnRespawn;
        this.confiscateInventoryOnJail = confiscateInventoryOnJail;
        this.jailPropertyStaysInJail = jailPropertyStaysInJail;
        this.exitJailViaCommandTeleport = exitJailViaCommandTeleport;
        this.exitJailViaPluginTeleport = exitJailViaPluginTeleport;
        this.exitJailViaEnderPearl = exitJailViaEnderPearl;
        this.exitJailViaChorusFruit = exitJailViaChorusFruit;
        this.exitJailViaNetherPortal = exitJailViaNetherPortal;
        this.exitJailViaEndPortal = exitJailViaEndPortal;
        this.exitJailViaEndGateway = exitJailViaEndGateway;
        this.exitJailViaSpectate = exitJailViaSpectate;
        this.exitJailViaDismount = exitJailViaDismount;
        this.exitJailViaExitBed = exitJailViaExitBed;
        this.exitJailViaUnknown = exitJailViaUnknown;
        this.releaseTeleportWorld = releaseTeleportWorld;
        this.releaseTeleportX = releaseTeleportX;
        this.releaseTeleportY = releaseTeleportY;
        this.releaseTeleportZ = releaseTeleportZ;
        this.releaseTeleportYaw = releaseTeleportYaw;
        this.releaseTeleportPitch = releaseTeleportPitch;
        this.fugitiveGraceSeconds = fugitiveGraceSeconds;
        this.fugitiveGraceActionBarMiniMessage = fugitiveGraceActionBarMiniMessage;
        this.fugitiveGraceSoundFirst = fugitiveGraceSoundFirst;
        this.fugitiveGraceSoundSecond = fugitiveGraceSoundSecond;
        this.fugitiveGraceSoundThird = fugitiveGraceSoundThird;
        this.fugitiveGraceFinalSound = fugitiveGraceFinalSound;
        this.fugitiveWantedReason = fugitiveWantedReason;
        this.fugitiveWantedSentenceMultiplier = fugitiveWantedSentenceMultiplier;
        this.recaptureOnDeathReason = recaptureOnDeathReason;
        this.fugitiveWantedLevels = fugitiveWantedLevels;
        this.forfeitBelongingsOnRecapture = forfeitBelongingsOnRecapture;
    }

    public JailingConfig(@NotNull GeneratedJailingConfig generated) {
        this(
                generated.getSentenceTaskIntervalSeconds(),
                generated.getSentenceAutosaveIntervalSeconds(),
                generated.isReturnToJailOnRespawn(),
                generated.isConfiscateInventoryOnJail(),
                generated.isJailPropertyStaysInJail(),
                generated.isExitJailViaCommandTeleport(),
                generated.isExitJailViaPluginTeleport(),
                generated.isExitJailViaEnderPearl(),
                generated.isExitJailViaChorusFruit(),
                generated.isExitJailViaNetherPortal(),
                generated.isExitJailViaEndPortal(),
                generated.isExitJailViaEndGateway(),
                generated.isExitJailViaSpectate(),
                generated.isExitJailViaDismount(),
                generated.isExitJailViaExitBed(),
                generated.isExitJailViaUnknown(),
                generated.getReleaseTeleportWorld(),
                generated.getReleaseTeleportX(),
                generated.getReleaseTeleportY(),
                generated.getReleaseTeleportZ(),
                generated.getReleaseTeleportYaw(),
                generated.getReleaseTeleportPitch(),
                generated.getFugitiveGraceSeconds(),
                generated.getFugitiveGraceActionBarMiniMessage(),
                generated.getFugitiveGraceSoundFirst(),
                generated.getFugitiveGraceSoundSecond(),
                generated.getFugitiveGraceSoundThird(),
                generated.getFugitiveGraceFinalSound(),
                generated.getFugitiveWantedReason(),
                generated.getFugitiveWantedSentenceMultiplier(),
                generated.getRecaptureOnDeathReason(),
                generated.getFugitiveWantedLevels(),
                generated.isForfeitBelongingsOnRecapture()
        );
    }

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
     * Multiplier applied to the sentence a prisoner escapes from. The time it adds goes onto that
     * sentence, which is why a recapture can resume it instead of writing a new one. Floored at
     * zero.
     */
    public double getFugitiveWantedSentenceMultiplier() {
        return Math.max(0.0D, fugitiveWantedSentenceMultiplier);
    }

    /**
     * How wanted an escape makes a prisoner. The escape's cost in time is not read from here - it
     * is added straight onto the sentence they ran from.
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
     * is added straight onto the sentence they ran from.
     *
     * @return wanted levels filed on escape, never less than one
     */
    public int getFugitiveWantedLevels() {
        return Math.max(1, fugitiveWantedLevels);
    }

    /**
     * Whether a recaptured fugitive's haul is destroyed rather than dropped where they were caught.
     * It never joins what the property room is already holding for them either way.
     *
     * @return true to destroy it, false to drop it
     */
    public boolean isForfeitBelongingsOnRecapture() {
        return forfeitBelongingsOnRecapture;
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

    public boolean isReturnToJailOnRespawn() {
        return returnToJailOnRespawn;
    }

    /**
     * Whether a jailing takes the prisoner's belongings, held against that jailing and handed back
     * when they are freed. A missing key reads as {@code false}, leaving servers that never asked
     * for this playing as they did.
     */
    public boolean isConfiscateInventoryOnJail() {
        return confiscateInventoryOnJail;
    }

    /**
     * Whether what a prisoner produces or drops inside is marked as the prison's, and so cannot be
     * picked up by anybody else or stored anywhere the outside can reach. A missing key reads as
     * {@code false}: nothing is marked that the enforcement side was never asked to police.
     */
    public boolean isJailPropertyStaysInJail() {
        return jailPropertyStaysInJail;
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
