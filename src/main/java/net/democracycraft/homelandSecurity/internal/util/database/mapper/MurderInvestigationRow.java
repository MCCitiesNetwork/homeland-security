package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One row of {@code murder-investigations}, keyed by its case.
 * <p>
 * {@code selfDefence} is a cache: the verdict is worked out again from the attacks on every load.
 * It is stored in {@code is_self_defence}, so the query selects that column {@code AS self_defence}.
 */
public record MurderInvestigationRow(
        @NotNull UUID investigationUniqueIdentifier,
        boolean selfDefence,
        @Nullable UUID corpseClueInvestigationUuid,
        @NotNull String deathCause
) {
}
