package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * The two corpse tables, {@code PlayerCorpseClue} and {@code TameableCorpseClue}.
 */
public interface CorpseClueMapper {

    /** Written once; a corpse already stored is left as it is, skin included. */
    void insertPlayerIfAbsent(@NotNull PlayerCorpseClueEntity entity);

    /** Written once; a corpse already stored is left as it is. */
    void insertTameableIfAbsent(@NotNull TameableCorpseClueEntity entity);

    /** Every player corpse of the cases in scope, in one query. */
    @NotNull List<PlayerCorpseClueEntity> selectPlayerCorpsesIn(@NotNull CaseScope scope);

    /** Every pet corpse of the cases in scope, in one query. */
    @NotNull List<TameableCorpseClueEntity> selectTameableCorpsesIn(@NotNull CaseScope scope);

    /** Puts a skin on a corpse saved without one. */
    void updatePlayerSkin(@NotNull UUID corpse,
                          @NotNull String value,
                          @Nullable String signature);
}
