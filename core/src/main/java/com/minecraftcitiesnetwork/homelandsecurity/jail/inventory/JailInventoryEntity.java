package com.minecraftcitiesnetwork.homelandsecurity.jail.inventory;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One row of {@code JailInventory}: belongings taken off a prisoner, held until they are freed.
 * <p>
 * Keyed by the prisoner: <strong>one row each, and the database enforces it.</strong> Two rows for
 * one player means two sets of belongings claiming the same inventory slots, and reconciling them
 * is how a prisoner loses half of what they own. That is exactly what happened when this was keyed
 * by the jailing instead. A fugitive is recaptured into the sentence they ran from rather than a
 * new one, and what they were carrying at large never comes in with them, so there is never a
 * second set to hold.
 * <p>
 * The row is deleted once everything in it is back in the owner's hands. {@code status} says where
 * in that life it is.
 *
 * @param jailChangeUuid         the jailing that took these belongings: the {@code changeUuid} of
 *                               its {@code JAIL} row. A deferred search checks itself against it on
 *                               the owner's next login
 * @param playerUniqueIdentifier the prisoner they belong to, and the key
 * @param status                 {@code AWAITING_CONFISCATION} (sentenced while offline, nothing
 *                               taken yet), {@code HELD} (taken, sentence running) or
 *                               {@code AWAITING_RETURN} (freed, still to be handed back)
 * @param storageBytes           the 36 main inventory slots, as {@code ItemStack.serializeItemsAsBytes}
 * @param armorBytes             the four armor slots, in the same encoding
 * @param offHandBytes           the off hand slot, in the same encoding
 */
public record JailInventoryEntity(
        @NotNull UUID jailChangeUuid,
        @NotNull UUID playerUniqueIdentifier,
        @NotNull String status,
        byte @Nullable [] storageBytes,
        byte @Nullable [] armorBytes,
        byte @Nullable [] offHandBytes,
        @Nullable Long confiscatedAtEpochMs,
        @Nullable Long releasedAtEpochMs
) {

    /** A row marking a prisoner owed a search, with nothing taken yet. */
    public static @NotNull JailInventoryEntity marker(@NotNull UUID jailChangeUuid,
                                                   @NotNull UUID playerUniqueIdentifier,
                                                   @NotNull String status) {
        return new JailInventoryEntity(jailChangeUuid, playerUniqueIdentifier, status,
                null, null, null, null, null);
    }

    /** The stored main inventory slots; empty when the row holds none. */
    public byte @NotNull [] storageBytesOrEmpty() {
        return storageBytes == null ? new byte[0] : storageBytes;
    }

    /** The stored armor slots; empty when the row holds none. */
    public byte @NotNull [] armorBytesOrEmpty() {
        return armorBytes == null ? new byte[0] : armorBytes;
    }

    /** The stored off hand slot; empty when the row holds none. */
    public byte @NotNull [] offHandBytesOrEmpty() {
        return offHandBytes == null ? new byte[0] : offHandBytes;
    }

    public @NotNull JailInventoryEntity withStatus(@NotNull String newStatus) {
        return new JailInventoryEntity(jailChangeUuid, playerUniqueIdentifier, newStatus,
                storageBytes, armorBytes, offHandBytes, confiscatedAtEpochMs, releasedAtEpochMs);
    }

    public @NotNull JailInventoryEntity withReleasedAtEpochMs(@Nullable Long newReleasedAtEpochMs) {
        return new JailInventoryEntity(jailChangeUuid, playerUniqueIdentifier, status,
                storageBytes, armorBytes, offHandBytes, confiscatedAtEpochMs, newReleasedAtEpochMs);
    }
}
