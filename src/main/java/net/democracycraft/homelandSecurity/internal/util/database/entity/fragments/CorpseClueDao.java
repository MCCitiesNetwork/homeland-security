package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.*;

/**
 * DAO fragment for corpse clues.
 */
public interface CorpseClueDao extends ClueDao {

    @Column(name = "time_of_death_epoch_ms", type = SqlType.BIGINT, nullable = false)
    long getTimeOfDeathEpochMs();
}
