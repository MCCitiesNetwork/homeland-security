package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.Column;
import net.democracycraft.homelandSecurity.internal.util.database.annotations.Index;
import net.democracycraft.homelandSecurity.internal.util.database.annotations.SqlType;
import net.democracycraft.homelandSecurity.internal.util.database.dao.Dao;

/**
 * Base investigation DAO fragment (no {@code @Table}).
 * <p>
 * This is intended to be inherited by concrete (final) investigation DAOs.
 */
public interface InvestigationDao extends Dao {

    @Column(name = "title_plain_text", type = SqlType.VARCHAR, length = 255, nullable = false)
    String getTitlePlainText();

    @Column(name = "status", type = SqlType.VARCHAR, length = 64, nullable = false)
    String getStatus();

    @Column(name = "created_at_epoch_ms", type = SqlType.BIGINT, nullable = false)
    long getCreatedAtEpochMs();

    /** Discriminator value (e.g. {@code MURDER}). */
    @Column(name = "investigation_type", type = SqlType.VARCHAR, length = 64, nullable = false)
    @Index
    String getInvestigationType();
}
