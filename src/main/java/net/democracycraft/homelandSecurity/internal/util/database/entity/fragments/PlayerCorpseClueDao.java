package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

/**
 * DAO fragment for player corpse clues.
 * <p>
 * Player corpse clues are a specialization of {@link CorpseClueDao} and therefore inherit the persisted
 * corpse UUID (which can be used to correlate with in-memory corpse entities).
 * <p>
 * Clues do not have their own DB identity in this model; they are stored as rows tied to an investigation via
 * {@code investigation_uuid}.
 */
public interface PlayerCorpseClueDao extends CorpseClueDao, InvestigationKeyDao {
}
