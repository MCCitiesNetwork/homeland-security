package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One row of {@code wanted_level_history}: an auditable change to a criminal's wanted level,
 * with who made it, why, and the case it came from, if any.
 *
 * @param sentenceMinutes minutes this charge adds to a sentence. Null on a charge filed before
 *                        charges carried time, and on every entry that is not a charge
 * @param removesChangeUuid the charge this entry removes, or null when it removes none
 * @param fineCents       cents this charge is fined when the player is jailed for it. Null on a
 *                        charge filed before charges carried a fine, which costs nothing, and on
 *                        every entry that is not a charge
 */
public record WantedLevelHistoryRow(
        @NotNull UUID changeUuid,
        @NotNull UUID criminalUniqueIdentifier,
        long changedAtEpochMs,
        int previousWantedLevel,
        int newWantedLevel,
        @Nullable String actorIdentifier,
        @Nullable String reason,
        @Nullable UUID investigationUniqueIdentifier,
        @Nullable String metadata,
        @Nullable Integer sentenceMinutes,
        @Nullable UUID removesChangeUuid,
        @Nullable Long fineCents
) {
}
