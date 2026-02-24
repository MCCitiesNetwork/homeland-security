package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;

/**
 * DAO fragment for corpse clues.
 */
public interface CorpseClueDao extends ClueDao {

    @Column(name = "time_of_death_epoch_ms", type = SqlType.BIGINT, nullable = false)
    long getTimeOfDeathEpochMs();
}
