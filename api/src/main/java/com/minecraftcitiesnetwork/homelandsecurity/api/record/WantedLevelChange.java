package com.minecraftcitiesnetwork.homelandsecurity.api.record;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * A change of a criminal's wanted level, as a caller asks for it: who made it, by how much, and
 * whatever else the caller has to say about it.
 * <p>
 * Name what the change has and leave the rest out, then hand it to
 * {@link CriminalRecord#recordWantedLevelChange}:
 * <pre>{@code
 * record.recordWantedLevelChange(WantedLevelChange.of(actor, points).reason(reason).sentenceMinutes(30).build());
 * }</pre>
 * The sentence, the fine, the victim and the judgement belong to a charge, so they are kept only
 * when the change raises the level.
 *
 * @param actorIdentifier text identifier of who caused the change (a player's UUID,
 *                        {@code admin:console}, {@code system:case-solved}, ...)
 * @param amount          the signed amount to apply
 * @param reason          why, when the caller says
 * @param investigation   the investigation the change belongs to, when it has one
 * @param metadata        a readable, labelled note about the change ({@code Victim: Steve}). The
 *                        history screens print it exactly as it is stored
 * @param sentenceMinutes the minutes the charge adds to a sentence. Empty for a charge priced at the
 *                        jail dialog's minutes per wanted point
 * @param fineCents       the fine the charge costs in cents; zero for none
 * @param victim          the victim named on a point filed by hand
 * @param judgedBy        the rule a point for a solved case was judged by
 */
public record WantedLevelChange(
        @NotNull String actorIdentifier,
        int amount,
        @NotNull Optional<String> reason,
        @NotNull Optional<UUID> investigation,
        @NotNull Optional<String> metadata,
        @NotNull OptionalInt sentenceMinutes,
        long fineCents,
        @NotNull Optional<UUID> victim,
        @NotNull Optional<ChargeJudgement> judgedBy
) {

    public WantedLevelChange {
        Objects.requireNonNull(actorIdentifier, "actorIdentifier");
    }

    /** Starts a change by the actor, of a signed amount of wanted points. */
    @Contract("_, _ -> new")
    public static @NotNull Builder of(@NotNull String actorIdentifier, int amount) {
        return new Builder(actorIdentifier, amount);
    }

    /** Builds a {@link WantedLevelChange}. Every value but the actor and the amount is optional. */
    public static final class Builder {
        private final @NotNull String actorIdentifier;
        private final int amount;
        private @NotNull Optional<String> reason = Optional.empty();
        private @NotNull Optional<UUID> investigation = Optional.empty();
        private @NotNull Optional<String> metadata = Optional.empty();
        private @NotNull OptionalInt sentenceMinutes = OptionalInt.empty();
        private long fineCents;
        private @NotNull Optional<UUID> victim = Optional.empty();
        private @NotNull Optional<ChargeJudgement> judgedBy = Optional.empty();

        private Builder(@NotNull String actorIdentifier, int amount) {
            this.actorIdentifier = actorIdentifier;
            this.amount = amount;
        }

        public @NotNull Builder reason(@NotNull String value) {
            this.reason = Optional.of(value);
            return this;
        }

        public @NotNull Builder investigation(@NotNull UUID value) {
            this.investigation = Optional.of(value);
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

        public @NotNull Builder fineCents(long value) {
            this.fineCents = value;
            return this;
        }

        public @NotNull Builder victim(@NotNull UUID value) {
            this.victim = Optional.of(value);
            return this;
        }

        public @NotNull Builder judgedBy(@NotNull ChargeJudgement value) {
            this.judgedBy = Optional.of(value);
            return this;
        }

        public @NotNull WantedLevelChange build() {
            return new WantedLevelChange(actorIdentifier, amount, reason, investigation, metadata, sentenceMinutes,
                    fineCents, victim, judgedBy);
        }
    }
}
