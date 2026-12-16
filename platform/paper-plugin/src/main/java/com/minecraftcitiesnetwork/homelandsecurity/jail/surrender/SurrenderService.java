package com.minecraftcitiesnetwork.homelandsecurity.jail.surrender;

import com.minecraftcitiesnetwork.homelandsecurity.api.notification.NotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailResult;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.notification.OfficerNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailMenuConfigProvider;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingEntryImp;
import com.minecraftcitiesnetwork.homelandsecurity.jail.WantedChargeLedger;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.RecaptureSentence;

/**
 * Turning yourself in: prices a surrender, and books the surrendering player in.
 * <p>
 * Internal on purpose. A surrender is a jailing with nobody on the other side of it, not a new kind
 * of thing, so nothing outside this plugin needs a contract for it - the same posture as
 * {@link WantedChargeLedger}, which is reached through {@link JailingManager}.
 *
 * <h2>Their own arresting officer</h2>
 * A booking has an officer, and here that is the surrendering player themselves:
 * {@code JailingEntryImp(player, player, jail)}. That is not a trick. It is what actually happened,
 * and it makes every one of the three things the jailing path uses an officer for come out right -
 * the failure messages reach the person standing there, the audit row records who did it, and the
 * arrest payout is refused because
 * {@link com.minecraftcitiesnetwork.homelandsecurity.economy.PolicePayouts#forArrest} will not pay
 * somebody for bringing themselves in.
 */
public final class SurrenderService {

    /**
     * The note stored on the jail record, shown by the history screens through {@code %metadata%}.
     * <p>
     * Recorded because the row does not otherwise say this. The actor is the prisoner's own
     * identifier, which nearly says it - but an officer who cuffs themselves produces the same
     * actor, and the reason is a config template staff can rewrite or blank. A jailing has to be
     * able to state what it was rather than be inferred from what it looks like, and it has to be
     * stated when it happens: a surrender not recorded as one can never be shown to have been one.
     * <p>
     * A readable line rather than structured data, the same as
     * {@link com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedCreateMenu}'s
     * victim note. The screens print metadata as it is, so anything machine-shaped here would be
     * shown to players verbatim.
     */
    private static final @NotNull String SURRENDER_METADATA = "Surrendered";

    private final @NotNull Supplier<JailingManager> jailingManagerSupplier;
    private final @NotNull Supplier<JailMenuConfigProvider> jailMenuConfigProvider;
    private final @NotNull Supplier<OfficerNotificationSettings> officerNotificationConfig;
    private final @NotNull Supplier<NotificationService> officerNotificationService;
    private final @NotNull Supplier<SurrenderConfig> surrenderConfig;
    private final @NotNull Supplier<PoliceRegionManager> policeRegionManager;
    private final @NotNull EventPublisher events;

    public SurrenderService(@NotNull Supplier<JailingManager> jailingManagerSupplier, @NotNull Supplier<JailMenuConfigProvider> jailMenuConfigProvider,
            @NotNull Supplier<OfficerNotificationSettings> officerNotificationConfig, @NotNull Supplier<NotificationService> officerNotificationService,
            @NotNull Supplier<SurrenderConfig> surrenderConfig, @NotNull Supplier<PoliceRegionManager> policeRegionManager, @NotNull EventPublisher events) {
        this.jailingManagerSupplier = jailingManagerSupplier;
        this.jailMenuConfigProvider = jailMenuConfigProvider;
        this.officerNotificationConfig = officerNotificationConfig;
        this.officerNotificationService = officerNotificationService;
        this.surrenderConfig = surrenderConfig;
        this.policeRegionManager = policeRegionManager;
        this.events = Objects.requireNonNull(events, "events");
    }

    /**
     * The sentence a surrender for these charges would file.
     * <p>
     * The arrest length - what the jail dialog suggests to officers for the same charges - scaled by
     * the surrender multiplier and floored at the configured minimum. Reading the officers' own
     * figure rather than a second one of its own is the point: the discount is meaningful only as a
     * fraction of what an arrest would have cost, and two independent figures would drift until it
     * stopped being one.
     *
     * @param record the record being answered for
     * @return the sentence in milliseconds, never zero or negative
     */
    private long sentenceMsFor(@NotNull CriminalRecord record) {
        Optional<SurrenderConfig> config = surrenderConfig();
        long minimumMs = config.map(SurrenderConfig::minimumSentenceMs).orElse(TimeUnit.MINUTES.toMillis(1));
        double multiplier = config.map(SurrenderConfig::sentenceMultiplier).orElse(1.0D);

        long arrestMs = arrestSentenceMsFor(record);
        return Math.max(minimumMs, (long) (arrestMs * multiplier));
    }

    /**
     * What walking in will actually cost this player.
     * <p>
     * A fugitive is not sentenced again - they go back to the sentence they ran from, plus a minute
     * for each minute at large - so what they owe is that, and no price read off their charges
     * would be true.
     *
     * @param player the player thinking about it
     * @param record their criminal record
     * @return the sentence in milliseconds
     */
    public long sentenceMsFor(@NotNull Player player, @NotNull CriminalRecord record) {
        long resuming = resumingSentenceMs(player);
        return resuming > 0L ? resuming : sentenceMsFor(record);
    }

    /**
     * What an arrest would cost them instead, which is what the surrender price is compared against.
     * A fugitive is offered no discount here because there is none to offer: an arrest resumes the
     * same sentence a surrender does.
     *
     * @param player the player thinking about it
     * @param record their criminal record
     * @return the sentence in milliseconds
     */
    public long arrestSentenceMsFor(@NotNull Player player, @NotNull CriminalRecord record) {
        long resuming = resumingSentenceMs(player);
        return resuming > 0L ? resuming : arrestSentenceMsFor(record);
    }

    /** What a fugitive would go back to serving, or zero for anybody who is not one. */
    private long resumingSentenceMs(@NotNull Player player) {
        return RecaptureSentence.of(jailingManagerSupplier.get(), player)
                .map(RecaptureSentence::totalMs)
                .orElse(0L);
    }

    /**
     * The sentence an <em>officer's</em> dialog would have opened on for these charges, which is
     * what a surrender is discounted from: every outstanding charge's own time, added up. Shown
     * beside the surrender price so the player can see what walking in saved them.
     *
     * @param record the record being answered for
     * @return the sentence in milliseconds, zero when nothing outstanding carries time
     */
    private long arrestSentenceMsFor(@NotNull CriminalRecord record) {
        int minutesPerUntimedPoint = WantedChargeLedger.minutesPerUntimedPoint(
                () -> jailMenuConfigProvider.get().jailConfirmMenuConfig());
        return TimeUnit.MINUTES.toMillis(WantedChargeLedger.outstandingSentenceMinutes(record, minutesPerUntimedPoint));
    }

    /**
     * Whether this player may turn themselves in right now, given the state their record is in.
     * <p>
     * Re-checked at the moment of the click as well as when the dialog is built: the dialog sits on
     * screen while the world keeps moving, and a click arrives from the client.
     *
     * @param player the player asking
     * @param record their criminal record
     * @return why they cannot, or {@link Availability#ALLOWED}
     */
    public @NotNull Availability availabilityFor(@NotNull Player player, @NotNull CriminalRecord record) {
        Optional<SurrenderConfig> loaded = surrenderConfig();
        if (loaded.isEmpty()) {
            return Availability.DISABLED;
        }
        SurrenderConfig config = loaded.orElseThrow();
        if (!config.isEnabled()) {
            return Availability.DISABLED;
        }

        if (record.wantedLevel() <= 0) {
            return Availability.NOT_WANTED;
        }

        JailingManager jailingManager = jailingManagerSupplier.get();
        boolean fugitive = jailingManager.fugitiveManager().isFugitive(player);

        if (fugitive && !config.isAllowFugitives()) {
            return Availability.FUGITIVE_REFUSED;
        }

        // Only fugitives may be jailed while already sentenced, the same rule the arrest path
        // enforces. Somebody serving in their cell has nothing left to turn themselves in for.
        if (!fugitive && jailingManager.getRemainingSentenceMs(player.getUniqueId()).orElse(0L) > 0L) {
            return Availability.ALREADY_SERVING;
        }

        return Availability.ALLOWED;
    }

    /**
     * Books the player in.
     * <p>
     * Straight through the ordinary jailing path, with the player as their own officer, so a
     * surrender is a jailing in every way that matters afterwards: the wanted level clears, the
     * prisoner groups go on, a fugitive is recaptured into solitary and loses the flag, and the
     * sentence row is the same row every other part of the plugin reads.
     * <p>
     * Must be called on the main thread.
     *
     * @param player  the surrendering player
     * @param jail    the jail to book them into
     * @param record  their criminal record, read before jailing clears it
     * @param reasons the outstanding reasons, oldest first
     * @return the result of the jailing
     */
    public @NotNull JailResult surrender(
            @NotNull Player player,
            @NotNull Region jail,
            @NotNull CriminalRecord record,
            @NotNull List<String> reasons
    ) {
        // Both read now: the jailing below clears the level and settles every charge.
        int wantedLevel = record.wantedLevel();
        long sentenceMs = sentenceMsFor(player, record);

        JailResult result = jailingManagerSupplier.get().jailPlayer(
                new JailingEntryImp(player, player, jail),
                buildReason(player, jail, wantedLevel, reasons),
                sentenceMs,
                SURRENDER_METADATA
        );

        // Announced from here rather than from the dialog: the broadcast belongs to the surrender
        // happening, not to the screen that happened to ask for it.
        switch (result) {
            case JailResult.Jailed _ -> {
                broadcastSurrender(player, jail, wantedLevel);
                events.publish(new PlayerSurrenderedEvent(player, jail, wantedLevel));
            }
            case JailResult.Refused _ -> {
            }
        }

        return result;
    }

    /**
     * Tells officers on duty that somebody walked in, the same way they are told somebody became
     * wanted. Worth a line: it is a suspect they no longer have to go looking for.
     */
    private void broadcastSurrender(@NotNull Player player, @NotNull Region jail, int wantedLevel) {
        OfficerNotificationSettings config;
        try {
            config = officerNotificationConfig.get();
        } catch (IllegalStateException notLoadedYet) {
            return;
        }

        config.getPlayerSurrenderedNotification(Map.of(
                        "%player%", player.getName(),
                        "%wanted_level%", String.valueOf(wantedLevel),
                        "%jail%", jail.identifier()
                ))
                .ifPresent(message -> officerNotificationService.get().broadcast(
                        HomelandSecurityPermission.OFFICER, message));
    }

    /**
     * The reason written onto the jail record, with the outstanding charges rendered into it the
     * same way the officer's dialog pre-fills its reason box.
     */
    public @NotNull String buildReason(
            @NotNull Player player,
            @NotNull Region jail,
            int wantedLevel,
            @NotNull List<String> reasons
    ) {
        String template = surrenderConfig().map(SurrenderConfig::reason).orElse("");
        if (template.isBlank()) {
            return "Turned themselves in";
        }

        String resolved = template;
        for (Map.Entry<String, String> placeholder : reasonPlaceholders(player, jail, wantedLevel, reasons).entrySet()) {
            resolved = resolved.replace(placeholder.getKey(), placeholder.getValue());
        }
        return resolved;
    }

    /**
     * The placeholders a surrender resolves, shared by the record reason and the dialog so the two
     * cannot describe the same surrender differently.
     */
    public @NotNull Map<String, String> reasonPlaceholders(
            @NotNull Player player,
            @NotNull Region jail,
            int wantedLevel,
            @NotNull List<String> reasons
    ) {
        return Map.of(
                "%player%", player.getName(),
                "%player_name%", player.getName(),
                "%jail%", jail.identifier(),
                "%jail_name%", jail.identifier(),
                "%wanted_level%", String.valueOf(wantedLevel),
                "%wanted_reasons%", formatReasons(reasons)
        );
    }

    /**
     * Renders the outstanding reasons through the officer dialog's own separator and empty text,
     * so a surrender's record reads like an arrest's.
     */
    public @NotNull String formatReasons(@NotNull List<String> reasons) {
        try {
            return jailMenuConfigProvider.get().jailConfirmMenuConfig().formatWantedReasons(reasons);
        } catch (IllegalStateException notLoadedYet) {
            return reasons.isEmpty() ? JailConfirmMenuSettings.DEFAULT_REASONS_EMPTY
                    : String.join(JailConfirmMenuSettings.DEFAULT_REASONS_SEPARATOR, reasons);
        }
    }

    private @NotNull Optional<SurrenderConfig> surrenderConfig() {
        try {
            return Optional.of(surrenderConfig.get());
        } catch (IllegalStateException notLoadedYet) {
            return Optional.empty();
        }
    }

    /**
     * The processing room the player is standing in, or empty when they are not in one.
     * <p>
     * The region itself, not just the fact of being inside one: the surrender screen has to know
     * which station is booking them so it can resolve the jail bound to it.
     */
    public @NotNull Optional<Region> processingRoomAt(@NotNull Player player) {
        var position = Positions.of(player);

        // Scoped to their own world: WorldGuard's contains() is coordinates only, so a room in
        // another world sitting at the same numbers would otherwise answer for this one.
        var rooms = policeRegionManager.get()
                .getPoliceRegions(PoliceFlagType.PROCESSING_ROOM, position.getWorld());

        for (Region region : rooms) {
            if (region.worldGuardRegion()
                    .contains(position.getBlockX(), position.getBlockY(), position.getBlockZ())) {
                return Optional.of(region);
            }
        }
        return Optional.empty();
    }

    /**
     * Why a surrender is or is not on offer.
     */
    public enum Availability {
        /** They may turn themselves in. */
        ALLOWED,
        /** Surrenders are switched off. */
        DISABLED,
        /** Nothing outstanding to answer for. */
        NOT_WANTED,
        /** Already serving in their cell; there is nothing to surrender to. */
        ALREADY_SERVING,
        /** A fugitive, and fugitives are not allowed to walk back in. */
        FUGITIVE_REFUSED
    }
}
