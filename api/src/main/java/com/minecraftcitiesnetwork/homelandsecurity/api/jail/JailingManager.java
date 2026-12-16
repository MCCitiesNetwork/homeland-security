package com.minecraftcitiesnetwork.homelandsecurity.api.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Manager responsible for jailing players in police regions.
 * <p>
 * Provides methods to teleport players to jail regions, find available
 * jail regions, and check if players are currently in jail.
 */
public interface JailingManager {

    void load();

    /**
     * Jails a player in a specific region.
     * <p>
     * The region must have a teleport location configured.
     *
     * @return the result of the jailing operation
     */
    @NotNull JailResult jailPlayer(
            @NotNull JailingEntry entry,
            @NotNull String reason,
            long sentenceMs
    );

    /**
     * Jails a player, attaching metadata to the jail record.
     * <p>
     * Same single jailing path as the three-argument form, which delegates here. The metadata rides
     * along on the record rather than being written anywhere else, so a jailing and the context it
     * happened in cannot come apart - the same arrangement the wanted ledger uses.
     *
     * @param metadata a readable, labelled note about this jailing, shown by the history screens as
     *                 it is - not structured data
     * @return the result of the jailing operation
     */
    @NotNull JailResult jailPlayer(
            @NotNull JailingEntry entry,
            @NotNull String reason,
            long sentenceMs,
            @NotNull String metadata
    );

    @NotNull FugitiveManager fugitiveManager();

    /**
     * The reasons a criminal is still answerable for: every wanted entry filed since their last
     * jailing.
     * <p>
     * A jailing settles the record up to the moment it happened — whatever they were wanted for
     * before being locked up, they served for — so only what came after still counts. Lives on the
     * jailing manager because that is the rule being expressed: what a jailing does and does not
     * cover.
     *
     * @param record the criminal's record
     * @return the outstanding reasons, oldest first; empty when nothing is pending
     */
    @NotNull List<String> getOutstandingWantedReasons(@NotNull CriminalRecord record);

    /**
     * Gets the player's active sentence: their most recent jailing, as it stands at this
     * moment. Its times change as the sentence is served, so the copy returned goes stale; read the remaining time through
     * {@link #getRemainingSentenceMs}.
     *
     * @param playerUniqueIdentifier the player to look up
     * @return the active sentence row, or empty if the player has no outstanding sentence
     */
    @NotNull Optional<SentenceSnapshot> getActiveSentence(@NotNull UUID playerUniqueIdentifier);

    /**
     * Gets the player's remaining sentence time, live: while the sentence is being served the
     * value advances with the wall clock on every read, so displays are exact between task runs.
     *
     * @param playerUniqueIdentifier the player to look up
     * @return remaining milliseconds, or empty if the player has no outstanding sentence
     */
    @NotNull OptionalLong getRemainingSentenceMs(@NotNull UUID playerUniqueIdentifier);

    /**
     * Reduces the player's outstanding sentence and checkpoints the row. The single write path
     * for sentence credits: the jail mine, bail, admin commutations.
     * <p>
     * A reduction that brings the remaining time to zero triggers the release flow.
     *
     * @param playerUniqueIdentifier the sentenced player
     * @param creditMs               milliseconds to subtract
     * @param reason                 human readable reason, for the audit trail
     * @return a future completing once the checkpoint (and any triggered release) is persisted
     */
    @NotNull CompletableFuture<Void> reduceSentence(@NotNull UUID playerUniqueIdentifier, long creditMs, @NotNull String reason);

    /**
     * Rewrites the time a player still owes, in one read-modify-write so the sentence clock cannot
     * advance between reading the remaining time and setting the new one.
     * <p>
     * The single write path behind every sentence change; {@link #reduceSentence} is the jail mine
     * and bail's entry into it. Landing on zero releases the player through the normal release flow,
     * crediting {@code actorIdentifier} for it.
     *
     * @param playerUniqueIdentifier the sentenced player
     * @param adjustment             how {@code amountMs} applies to what they still owe
     * @param amountMs               the amount to add, subtract or set; never negative
     * @param actorIdentifier        who is changing it, e.g. a player's UUID
     * @param reason                 human readable reason, for the audit trail
     * @return a future completing once the change (and any triggered release) is persisted
     */
    @NotNull CompletableFuture<Void> adjustSentence(
            @NotNull UUID playerUniqueIdentifier,
            @NotNull SentenceAdjustment adjustment,
            long amountMs,
            @NotNull String actorIdentifier,
            @NotNull String reason
    );

    /**
     * Books a fugitive back into the sentence they ran from.
     * <p>
     * Not a jailing: the escape already added to the sentence, so being caught resumes it rather
     * than handing down a new one. Seizes whatever they were carrying at large, files the recapture,
     * clears the escape charge and the fugitive flag, and starts the clock again.
     * <p>
     * Every way of being caught must come through here. A path that only clears the flag leaves the
     * escape charge outstanding, and the prisoner is arrested for it again as they walk out.
     *
     * @param prisoner        the fugitive being brought back in
     * @param actorIdentifier who caught them, or a {@code system:} identifier when nobody did
     * @param reason          the reason recorded against the recapture
     * @return a future completing once the recapture has been recorded. It also completes, at once and
     *         having done nothing, when a booking of the prisoner is already being written, which books
     *         them; so its completing does not promise that this call booked them
     */
    @NotNull CompletableFuture<Void> recaptureFugitive(
            @NotNull Player prisoner,
            @NotNull String actorIdentifier,
            @NotNull String reason
    );

    /**
     * How an amount of time applies to a sentence.
     */
    enum SentenceAdjustment {
        /** Adds the amount to what the player still owes. */
        ADD,
        /** Subtracts the amount, floored at zero. */
        REDUCE,
        /** Replaces what they owe with the amount. */
        SET
    }

    /**
     * Ends the player's active sentence: finalizes the {@code JAIL} row, writes the
     * {@code RELEASE} audit row, zeroes their wanted level, fires {@code PlayerReleasedEvent} and
     * moves them to the configured release point. The single exit from a sentence, whichever way it
     * ended — served, bailed, mined down or waived by staff — so everything that has to happen on
     * release happens exactly once and in one place.
     *
     * @param playerUniqueIdentifier the player to release
     * @param actorIdentifier        who released them, e.g. {@code "system:expiry"}
     * @param reason                 human readable reason
     * @return a future completing once the release is persisted
     */
    @NotNull CompletableFuture<Void> releaseSentence(@NotNull UUID playerUniqueIdentifier, @NotNull String actorIdentifier, @NotNull String reason);

    /**
     * Moves a freed player to the configured release point.
     * <p>
     * Called from {@link #releaseSentence} for every way a sentence can end, and again on join for
     * anyone freed while they were offline - a sentence that runs out, or an admin release, does not
     * wait for them to be here. Does nothing when no release point is configured, which leaves the
     * old behavior of prisoners walking out of the jail themselves.
     * <p>
     * Must be called on the main thread.
     *
     * @param player the freed player; nothing happens when they are not online
     */
    void teleportToReleasePoint(@NotNull Player player);

    /**
     * Pauses the player's sentence clock (quit, flagged fugitive) and checkpoints the row.
     *
     * @param playerUniqueIdentifier the sentenced player
     * @return a future completing once the checkpoint is persisted
     */
    @NotNull CompletableFuture<Void> pauseSentence(@NotNull UUID playerUniqueIdentifier);

    /**
     * Resumes the player's sentence clock (rejoin while not fugitive, recapture) and
     * checkpoints the row.
     *
     * @param playerUniqueIdentifier the sentenced player
     * @return a future completing once the checkpoint is persisted
     */
    @NotNull CompletableFuture<Void> resumeSentence(@NotNull UUID playerUniqueIdentifier);

    /**
     * Advances and persists every active sentence. Used by the periodic autosave and, blocking
     * with a timeout, by the plugin's {@code onDisable} flush — the one place where waiting on
     * this future is legitimate, because the scheduler is shutting down.
     *
     * @return a future completing once every active sentence row is saved
     */
    @NotNull CompletableFuture<Void> saveAllSentences();

    /**
     * Writes every active sentence on the calling thread, without touching the Bukkit scheduler.
     * <p>
     * The async repository dispatches its work through the scheduler, which refuses new tasks once
     * the plugin is disabling — so the shutdown flush cannot go through {@link #saveAllSentences()}.
     * This variant issues the update directly over the pooled connection instead. Only for
     * {@code onDisable}: it blocks on I/O.
     * <p>
     * It also files the belongings the property room took and has not stored yet, whether or not a
     * sentence was there to save: they are in memory only, and this is the last write before the
     * database closes.
     */
    void saveAllSentencesOnShutdown();

    @NotNull List<JailHistoryDto> jailHistoryDtos();

    @NotNull List<JailHistoryDto> getJailHistoryDtos(@NotNull Player player);

    /**
     * Finds an available jail region of the specified type across all worlds.
     * <p>
     * A region is considered available if it has a teleport location configured.
     *
     * @param type the type of jail region to find
     * @return an optional containing the region if found, empty otherwise
     */
    @NotNull Optional<Region> findAvailableJailRegion(@NotNull PoliceFlagType type);

    /**
     * Finds an available jail region of the specified type in a specific world.
     *
     * @param type  the type of jail region to find
     * @param world the world to search in
     * @return an optional containing the region if found, empty otherwise
     */
    @NotNull Optional<Region> findAvailableJailRegion(@NotNull PoliceFlagType type, @NotNull World world);

    /**
     * Finds the solitary confinement region bound to a jail through the solitary-confinement
     * WorldGuard flag, used for fugitives (recapture and death-respawn recapture).
     *
     * @param jailRegion the jail whose solitary confinement to look up
     * @return an optional containing the solitary region if one is bound to this jail
     */
    @NotNull Optional<Region> findSolitaryConfinementForJail(@NotNull Region jailRegion);

    /**
     * Finds the jail a processing room books its prisoners into, through the processing-room-jail
     * WorldGuard flag.
     * <p>
     * An arrest never needs this: the officer picks the jail from a menu. A surrender has nobody to
     * pick, so the room itself has to say where it sends people. A room with no flag, or one naming
     * a jail that no longer exists, falls back to any jail with a teleport point - preferring the
     * room's own world, so turning yourself in does not send you across the server.
     *
     * @param processingRoom the room somebody is being booked in at
     * @return the jail to send them to, or empty when no jail anywhere is usable
     */
    @NotNull Optional<Region> findJailForProcessingRoom(@NotNull Region processingRoom);

    /**
     * Checks if a player is currently located within any jail region.
     *
     * @param player the player to check
     * @return true if the player is in a jail region
     */
    boolean isInJailRegion(@NotNull Player player);

    boolean isJailed(@NotNull UUID uuid);

    /**
     * Gets the type of jail region the player is currently in, if any.
     *
     * @param player the player to check
     * @return an optional containing the jail type if in a jail region, empty otherwise
     */
    @NotNull Optional<PoliceFlagType> getCurrentJailType(@NotNull Player player);
}
