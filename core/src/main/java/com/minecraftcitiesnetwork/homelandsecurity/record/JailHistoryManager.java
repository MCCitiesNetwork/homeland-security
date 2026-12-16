package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.jail.PlayerJailedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.jail.PlayerReleasedEvent;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Manages the jail history for a specific criminal record.
 */
public class JailHistoryManager {

    private final @NotNull UUID ownerUniqueIdentifier;
    private final @NotNull List<JailHistoryDto> jailHistory;
    private @Nullable PlayerRecordManager playerRecordManager;
    private @NotNull EventPublisher eventPublisher = EventPublisher.bukkit();

    public JailHistoryManager(@NotNull UUID ownerUniqueIdentifier) {
        this.ownerUniqueIdentifier = ownerUniqueIdentifier;
        this.jailHistory = new ArrayList<>();
    }

    public JailHistoryManager(
            @NotNull UUID ownerUniqueIdentifier,
            @NotNull Collection<JailHistoryDto> history
    ) {
        this.ownerUniqueIdentifier = ownerUniqueIdentifier;
        this.jailHistory = new ArrayList<>(history);
    }

    /**
     * Sets the PlayerRecordManager for persisting history entries.
     *
     * @param playerRecordManager the manager to use for persistence
     */
    public void setPlayerRecordManager(@NotNull PlayerRecordManager playerRecordManager) {
        this.playerRecordManager = playerRecordManager;
    }

    /**
     * Redirects the announcement. Defaults to Bukkit's own dispatch; a test collects instead.
     *
     * @param eventPublisher where a jailing or release is announced
     */
    public void setEventPublisher(@NotNull EventPublisher eventPublisher) {
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher");
    }

    /**
     * Records a jail event, adds it to the history, and fires the PlayerJailedEvent.
     */
    public @NotNull JailHistoryDto recordJail(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            long sentenceLengthMs,
            @NotNull String metadata,
            @NotNull Player player,
            @NotNull Region region
    ) {
        return added(JailHistoryDto.createJail(ownerUniqueIdentifier, actorIdentifier, reason, jailRegionIdentifier,
                sentenceLengthMs, metadata), player, region);
    }

    /**
     * Records a jail event with no note, adds it to the history, and fires the PlayerJailedEvent.
     */
    public @NotNull JailHistoryDto recordJail(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            long sentenceLengthMs,
            @NotNull Player player,
            @NotNull Region region
    ) {
        return added(JailHistoryDto.createJail(ownerUniqueIdentifier, actorIdentifier, reason, jailRegionIdentifier,
                sentenceLengthMs), player, region);
    }

    private @NotNull JailHistoryDto added(@NotNull JailHistoryDto entry, @NotNull Player player, @NotNull Region region) {
        jailHistory.add(entry);

        // Fire the event
        eventPublisher.publish(new PlayerJailedEvent(entry, player, region));

        return entry;
    }

    /**
     * Records a recapture and adds it to the history.
     * <p>
     * No jailed event is fired: they were sentenced when the JAIL event fired, and that sentence is
     * still the one running. The jailing manager fires {@code PlayerRecapturedEvent} itself, since
     * it holds the player and this record does not.
     */
    public @NotNull JailHistoryDto recordRecapture(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            @NotNull String metadata
    ) {
        JailHistoryDto entry = JailHistoryDto.createRecapture(ownerUniqueIdentifier, actorIdentifier, reason,
                jailRegionIdentifier, metadata);
        jailHistory.add(entry);
        return entry;
    }

    /**
     * Records a recapture with no note and adds it to the history. As the form with a note.
     */
    public @NotNull JailHistoryDto recordRecapture(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier
    ) {
        JailHistoryDto entry = JailHistoryDto.createRecapture(ownerUniqueIdentifier, actorIdentifier, reason,
                jailRegionIdentifier);
        jailHistory.add(entry);
        return entry;
    }

    /**
     * Records a release event, adds it to the history, and fires the PlayerReleasedEvent.
     */
    public @NotNull JailHistoryDto recordRelease(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            long sentenceLengthMs,
            @NotNull String metadata,
            @NotNull OfflinePlayer player
    ) {
        return released(JailHistoryDto.createRelease(ownerUniqueIdentifier, actorIdentifier, reason,
                jailRegionIdentifier, sentenceLengthMs, metadata), player);
    }

    /**
     * Records a release event with no note, adds it to the history, and fires the PlayerReleasedEvent.
     */
    public @NotNull JailHistoryDto recordRelease(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            long sentenceLengthMs,
            @NotNull OfflinePlayer player
    ) {
        return released(JailHistoryDto.createRelease(ownerUniqueIdentifier, actorIdentifier, reason,
                jailRegionIdentifier, sentenceLengthMs), player);
    }

    private @NotNull JailHistoryDto released(@NotNull JailHistoryDto entry, @NotNull OfflinePlayer player) {
        jailHistory.add(entry);

        // Fire the event
        eventPublisher.publish(new PlayerReleasedEvent(entry, player));

        return entry;
    }

    /**
     * Forgets jail events as if they had never happened. Nothing is announced; the caller deletes
     * the stored rows.
     *
     * @param changeUuids the events to forget
     */
    public void erase(@NotNull Set<UUID> changeUuids) {
        jailHistory.removeIf(entry -> changeUuids.contains(entry.changeUuid()));
    }

    /**
     * Swaps in an amended copy of an event this record already holds, matched by {@code changeUuid}.
     *
     * @param amended the amended event
     */
    public void replace(@NotNull JailHistoryDto amended) {
        jailHistory.replaceAll(entry -> entry.changeUuid().equals(amended.changeUuid()) ? amended : entry);
    }

    /**
     * Gets the unmodifiable collection of jail history entries.
     * * @return the jail history
     */
    public @NotNull Collection<JailHistoryDto> jailHistory() {
        return Collections.unmodifiableList(jailHistory);
    }
}