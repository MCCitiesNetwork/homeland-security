package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Whose record one charge in {@code record_void_charges} was on, and the void holding it. A void's
 * charge count and the players it named are both read off these rows.
 */
public record VoidChargeHolderRow(@NotNull UUID voidUuid, @NotNull UUID criminalUniqueIdentifier) {
}
