package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Whose record one charge in {@code RecordVoidCharge} was on, and the void holding it. A void's
 * charge count and the players it named are both read off these rows.
 */
public record VoidChargeHolderEntity(@NotNull UUID voidUuid, @NotNull UUID criminalUniqueIdentifier) {
}
