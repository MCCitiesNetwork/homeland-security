package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.democracyLib.api.database.annotations.*;

import java.util.UUID;

/**
 * Base investigation DAO fragment (no {@code @Table}).
 * <p>
 * This is intended to be inherited by concrete (final) investigation DAOs.
 */
@Table("investigations")
public interface InvestigationDao {

    @Column(name = "title_plain_text", type = SqlType.VARCHAR, length = 256, nullable = false)
    String getTitlePlainText();

    @Column(name = "description_plain_text", type = SqlType.TEXT, nullable = false)
    String getStatus();

    @Column(name = "created_at_epoch_ms", type = SqlType.BIGINT, nullable = false)
    long getCreatedAtEpochMs();

    /** Discriminator value (e.g. {@code MURDER}). */
    @Column(name = "investigation_type", type = SqlType.VARCHAR, length = 36)
    @Index
    String getInvestigationType();

    @Column(name = "investigation_unique_identifier", type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    UUID getUniqueIdentifier();
}
