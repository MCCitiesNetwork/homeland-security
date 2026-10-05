package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.*;

import java.util.UUID;

/**
 * Stores an auditable history of wanted level changes.
 * Records every increase or decrease of a criminal's wanted level,
 * including the actor who made the change, reason, and linked investigation (if any).
 */
@Table("wanted_level_history")
public interface WantedLevelHistoryDao {

    @Column(name = "change_uuid", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    UUID getChangeUuid();

    @Column(name = "criminal_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getCriminalUniqueIdentifier();

    @Column(name = "changed_at_epoch_ms", nullable = false, type = SqlType.BIGINT)
    long getChangedAtEpochMs();

    @Column(name = "previous_wanted_level", nullable = false, type = SqlType.INT)
    int getPreviousWantedLevel();

    @Column(name = "new_wanted_level", nullable = false, type = SqlType.INT)
    int getNewWantedLevel();

    @Column(name = "actor_identifier", nullable = true, type = SqlType.VARCHAR, length = 255)
    String getActorIdentifier();

    @Column(name = "reason", nullable = true, type = SqlType.TEXT)
    String getReason();

    @Column(name = "investigation_unique_identifier", nullable = true, type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getInvestigationUniqueIdentifier();

    @Column(name = "metadata", nullable = true, type = SqlType.TEXT)
    String getMetadata();

    /**
     * Minutes this charge adds to a sentence. Null on a charge filed before charges carried time,
     * and on every entry that is not a charge.
     */
    @Column(name = "sentence_minutes", nullable = true, type = SqlType.INT)
    Integer getSentenceMinutes();

    /** The charge this entry removes, or null when it removes none. */
    @Column(name = "removes_change_uuid", nullable = true, type = SqlType.VARCHAR, length = 36)
    UUID getRemovesChangeUuid();

    /**
     * Cents this charge is fined when the player is jailed for it. Null on a charge filed before
     * charges carried a fine, which costs nothing, and on every entry that is not a charge.
     */
    @Column(name = "fine_cents", nullable = true, type = SqlType.BIGINT)
    Long getFineCents();
}
