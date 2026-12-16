package com.minecraftcitiesnetwork.homelandsecurity.api.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.Dto;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * DTO for a wanted level history entry.
 * <p>
 * Records every increase or decrease of a criminal's wanted level,
 * including the actor who made the change, the reason, and any linked investigation. A new entry is
 * made with {@link #builder}.
 *
 * @param changeUuid the unique UUID of this specific history change entry
 * @param criminalUniqueIdentifier the UUID of the criminal whose wanted level was changed
 * @param changedAtEpochMs the timestamp when the wanted level change occurred, in epoch milliseconds
 * @param previousWantedLevel the wanted level the criminal had before this change
 * @param newWantedLevel the new wanted level after the change was applied
 * @param actorIdentifier the identifier (e.g., UUID string, name, or system tag) of the actor who made the
 *        wanted level change, or empty if not applicable/unknown
 * @param reason the reason or justification for the wanted level change, or empty if not provided
 * @param investigationUniqueIdentifier the UUID of the investigation linked to this wanted level change, or
 *        empty if there is no linked investigation
 * @param metadata the note recorded with this change - a readable, labelled line such as {@code Victim: Steve},
 *        not structured data. The history screens render it through {@code %metadata%} exactly as it is
 *        stored, so whatever is here is shown to players verbatim. Empty if the entry has none.
 * @param sentenceMinutes the minutes of sentence this charge adds. Empty on a charge filed before charges
 *        carried time of their own, which is priced at the jail dialog's minutes per wanted point instead, and
 *        on every entry that is not a charge.
 * @param removesChangeUuid the {@link #changeUuid()} of the charge this entry removes, or empty when this entry
 *        removes none. A removal names the one charge it takes back, so that charge's points and time both leave
 *        the record together. A release that clears the whole level names none.
 * @param fineCents the fine this charge costs, in cents, or empty when the charge has none. Levied when the
 *        player is jailed for the charge. Empty on a charge filed before charges carried a fine, which costs
 *        nothing, and on every entry that is not a charge.
 * @param victimUniqueIdentifier the victim an officer named on a point filed by hand. Empty on every other
 *        entry, and on a point filed before the victim was kept as an account, whose name is still in
 *        {@link #metadata()}.
 * @param judgedBy the rule a point for a solved case was judged by. Empty on an entry no rule judged, such as a
 *        point an officer filed by hand, and on a point filed before the rule was kept.
 */
public record WantedLevelHistoryEntryDto(
        @NotNull UUID changeUuid,
        @NotNull UUID criminalUniqueIdentifier,
        long changedAtEpochMs,
        int previousWantedLevel,
        int newWantedLevel,
        @NotNull Optional<String> actorIdentifier,
        @NotNull Optional<String> reason,
        @NotNull Optional<UUID> investigationUniqueIdentifier,
        @NotNull Optional<String> metadata,
        @NotNull OptionalInt sentenceMinutes,
        @NotNull Optional<UUID> removesChangeUuid,
        @NotNull OptionalLong fineCents,
        @NotNull Optional<UUID> victimUniqueIdentifier,
        @NotNull Optional<ChargeJudgement> judgedBy
) implements Dto {

    public WantedLevelHistoryEntryDto {
        previousWantedLevel = Math.max(0, previousWantedLevel);
        newWantedLevel = Math.max(0, newWantedLevel);
        sentenceMinutes = sentenceMinutes.isEmpty() ? sentenceMinutes : OptionalInt.of(Math.max(0, sentenceMinutes.getAsInt()));
        // No fine has one form: empty. A zero or negative one is no fine at all.
        fineCents = fineCents.isEmpty() || fineCents.getAsLong() <= 0L
                ? OptionalLong.empty() : fineCents;
    }

    /** This entry with the victim's account and the name that stands in the note, and nothing else changed. */
    public @NotNull WantedLevelHistoryEntryDto withVictim(@NotNull UUID victim, @NotNull String note) {
        return new WantedLevelHistoryEntryDto(changeUuid, criminalUniqueIdentifier, changedAtEpochMs,
                previousWantedLevel, newWantedLevel, actorIdentifier, reason, investigationUniqueIdentifier,
                Optional.of(note), sentenceMinutes, removesChangeUuid, fineCents, Optional.of(victim), judgedBy);
    }

    /**
     * Whether this entry raised the wanted level, which is what makes it a charge.
     *
     * @return true when the level went up
     */
    public boolean isCharge() {
        return newWantedLevel() > previousWantedLevel();
    }

    /**
     * Starts an entry for a change of wanted level. Name what it has, then {@link Builder#build()}:
     * an entry has no actor, reason, case or note until it is given one.
     */
    @Contract("_, _, _ -> new")
    public static @NotNull Builder builder(@NotNull UUID criminalUUID, int previousLevel, int newLevel) {
        return new Builder(criminalUUID, previousLevel, newLevel);
    }

    /** Builds an entry for {@link #builder}. Every value but the three it starts with is optional. */
    public static final class Builder {
        private final @NotNull UUID criminalUUID;
        private final int previousLevel;
        private final int newLevel;
        private @NotNull UUID changeUuid = UUID.randomUUID();
        private long changedAtEpochMs = System.currentTimeMillis();
        private @NotNull Optional<String> actorIdentifier = Optional.empty();
        private @NotNull Optional<String> reason = Optional.empty();
        private @NotNull Optional<UUID> investigationUUID = Optional.empty();
        private @NotNull Optional<String> metadata = Optional.empty();
        private @NotNull OptionalInt sentenceMinutes = OptionalInt.empty();
        private @NotNull Optional<UUID> removesChangeUuid = Optional.empty();
        private @NotNull OptionalLong fineCents = OptionalLong.empty();
        private @NotNull Optional<UUID> victimUniqueIdentifier = Optional.empty();
        private @NotNull Optional<ChargeJudgement> judgedBy = Optional.empty();

        private Builder(@NotNull UUID criminalUUID, int previousLevel, int newLevel) {
            this.criminalUUID = criminalUUID;
            this.previousLevel = previousLevel;
            this.newLevel = newLevel;
        }

        /** Fixes the entry's own id, which a new entry draws at random. */
        public @NotNull Builder changeUuid(@NotNull UUID value) {
            this.changeUuid = value;
            return this;
        }

        /** Fixes the time of the change, which a new entry takes from the clock. */
        public @NotNull Builder changedAt(long epochMs) {
            this.changedAtEpochMs = epochMs;
            return this;
        }

        public @NotNull Builder actor(@NotNull String value) {
            this.actorIdentifier = Optional.of(value);
            return this;
        }

        public @NotNull Builder reason(@NotNull String value) {
            this.reason = Optional.of(value);
            return this;
        }

        public @NotNull Builder investigation(@NotNull UUID value) {
            this.investigationUUID = Optional.of(value);
            return this;
        }

        public @NotNull Builder metadata(@NotNull String value) {
            this.metadata = Optional.of(value);
            return this;
        }

        public @NotNull Builder sentenceMinutes(int value) {
            this.sentenceMinutes = OptionalInt.of(value);
            return this;
        }

        public @NotNull Builder removes(@NotNull UUID value) {
            this.removesChangeUuid = Optional.of(value);
            return this;
        }

        /** The fine in cents; a zero or negative one is no fine at all. */
        public @NotNull Builder fineCents(long value) {
            this.fineCents = OptionalLong.of(value);
            return this;
        }

        public @NotNull Builder victim(@NotNull UUID value) {
            this.victimUniqueIdentifier = Optional.of(value);
            return this;
        }

        public @NotNull Builder judgedBy(@NotNull ChargeJudgement value) {
            this.judgedBy = Optional.of(value);
            return this;
        }

        public @NotNull WantedLevelHistoryEntryDto build() {
            return new WantedLevelHistoryEntryDto(changeUuid, criminalUUID, changedAtEpochMs, previousLevel, newLevel,
                    actorIdentifier, reason, investigationUUID, metadata, sentenceMinutes, removesChangeUuid, fineCents,
                    victimUniqueIdentifier, judgedBy);
        }
    }
}
