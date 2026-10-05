package net.democracycraft.homelandSecurity.api.data.record;

import net.democracycraft.homelandSecurity.api.data.Dto;
import net.democracycraft.homelandSecurity.internal.data.record.WantedLevelHistoryEntryDtoImp;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.OptionalLong;
import java.util.UUID;

/**
 * DTO for a wanted level history entry.
 * <p>
 * Records every increase or decrease of a criminal's wanted level,
 * including the actor who made the change, the reason, and any linked investigation.
 */
public interface WantedLevelHistoryEntryDto extends Dto {

    /**
     * Gets the unique UUID of this specific history change entry.
     *
     * @return the change entry's UUID
     */
    @NotNull UUID changeUuid();

    /**
     * Gets the UUID of the criminal whose wanted level was changed.
     *
     * @return the criminal's UUID
     */
    @NotNull UUID criminalUniqueIdentifier();

    /**
     * Gets the timestamp when the wanted level change occurred.
     *
     * @return change timestamp in epoch milliseconds
     */
    long changedAtEpochMs();

    /**
     * Gets the wanted level the criminal had before this change.
     *
     * @return the previous wanted level
     */
    int previousWantedLevel();

    /**
     * Gets the new wanted level after the change was applied.
     *
     * @return the new wanted level
     */
    int newWantedLevel();

    /**
     * Gets the identifier (e.g., UUID string, name, or system tag) of the actor
     * who made the wanted level change.
     *
     * @return the actor's identifier, or null if not applicable/unknown
     */
    @Nullable String actorIdentifier();

    /**
     * Gets the reason or justification for the wanted level change.
     *
     * @return the reason for the change, or null if not provided
     */
    @Nullable String reason();

    /**
     * Gets the UUID of the investigation linked to this wanted level change, if any.
     *
     * @return the linked investigation's UUID, or null if there is no linked investigation
     */
    @Nullable UUID investigationUniqueIdentifier();

    /**
     * Gets the note recorded with this change - a readable, labelled line such as
     * {@code Victim: Steve}, not structured data.
     * <p>
     * The history screens render it through {@code %metadata%} exactly as it is stored, so whatever
     * is here is shown to players verbatim.
     *
     * @return the note, or null if the entry has none
     */
    @Nullable String metadata();

    /**
     * Gets the minutes of sentence this charge adds.
     * <p>
     * Null on a charge filed before charges carried time of their own, which is priced at the jail
     * dialog's minutes per wanted point instead, and on every entry that is not a charge.
     *
     * @return the minutes this charge adds, or null
     */
    @Nullable Integer sentenceMinutes();

    /**
     * Gets the charge this entry removes.
     * <p>
     * A removal names the one charge it takes back, so that charge's points and time both leave the
     * record together. A release that clears the whole level names none.
     *
     * @return the {@link #changeUuid()} of the removed charge, or null when this entry removes none
     */
    @Nullable UUID removesChangeUuid();

    /**
     * Gets the fine this charge costs, in cents.
     * <p>
     * Levied when the player is jailed for the charge. Empty on a charge filed before charges carried
     * a fine, which costs nothing, and on every entry that is not a charge.
     *
     * @return the fine in cents, or empty when the charge has none
     */
    @NotNull OptionalLong fineCents();

    /**
     * Whether this entry raised the wanted level, which is what makes it a charge.
     *
     * @return true when the level went up
     */
    default boolean isCharge() {
        return newWantedLevel() > previousWantedLevel();
    }

    @Contract("_, _, _, _, _, _, _ -> new")
    static @NotNull WantedLevelHistoryEntryDto create(
            @NotNull UUID criminalUUID,
            int previousLevel,
            int newLevel,
            @Nullable String actorIdentifier,
            @Nullable String reason,
            @Nullable UUID investigationUUID,
            @Nullable String metadata
    ){
        return WantedLevelHistoryEntryDtoImp.create(
                criminalUUID,
                previousLevel,
                newLevel,
                actorIdentifier,
                reason,
                investigationUUID,
                metadata
        );
    }
}