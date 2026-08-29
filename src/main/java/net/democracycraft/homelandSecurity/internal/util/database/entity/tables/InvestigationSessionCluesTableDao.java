package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.*;

import java.util.UUID;

/**
 * DAO for tracking the clues a progress session has interacted with.
 * <p>
 * Brushing a clue out of the crime scene and analyzing it with the investigation scanner are
 * different acts on the same clue, so every row carries a {@code discovery_type} discriminator
 * and a clue may legitimately appear twice for one session (once per type).
 */
@Table("investigation_session_clues")
public interface InvestigationSessionCluesTableDao {

    /**
     * Identity of a single clue-discovery entry. A session discovers many clues, so the key is
     * the entry itself: keying by session would let only one clue per session survive the upsert.
     */
    @Column(name = "entry_id", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    UUID getEntryId();

    @Column(name = "session_id", nullable = false, type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getSessionId();

    @Column(name = "clue_id", nullable = false, type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getClueId();

    /**
     * Which act this row records: {@code BRUSHED} (uncovered at the crime scene) or
     * {@code SCANNED} (analyzed with the investigation scanner).
     */
    @Column(name = "discovery_type", nullable = false, type = SqlType.VARCHAR, length = 16)
    @Index
    String getDiscoveryType();

    @Column(name = "discovered_at_epoch_ms", nullable = false, type = SqlType.BIGINT)
    long getDiscoveredAtEpochMs();
}

