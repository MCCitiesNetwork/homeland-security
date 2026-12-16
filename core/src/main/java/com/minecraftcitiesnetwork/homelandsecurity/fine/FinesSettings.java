package com.minecraftcitiesnetwork.homelandsecurity.fine;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * Whether charges are fined at jailing, who the fines go to when the jail names nobody, and how
 * often unpaid fines are collected. What each setting does is written above it in
 * {@code fines-config.yml}.
 *
 * @param enabled                   whether a jailing levies the fines of the charges it answers for
 * @param collectionIntervalSeconds seconds between collections from online debtors, floored at the
 *                                  minimum
 * @param defaultFineGovernment     the government owed a fine levied at a jail whose region names
 *                                  none, or empty when none is configured
 */
@ConfigSerializable
public record FinesSettings(
        @Setting("enabled") boolean enabled,
        @Setting("collection-interval-seconds") int collectionIntervalSeconds,
        @Setting("default-fine-government") @Required @NotNull String defaultFineGovernment
) {

    /** The shortest collection interval: each collection reads a balance from Treasury's database. */
    public static final int MINIMUM_COLLECTION_INTERVAL_SECONDS = 10;

    public FinesSettings {
        collectionIntervalSeconds = Math.max(MINIMUM_COLLECTION_INTERVAL_SECONDS, collectionIntervalSeconds);
        defaultFineGovernment = defaultFineGovernment.isBlank()
                ? "" : defaultFineGovernment.trim();
    }

    /** Whether a fine levied at a jail that names no government is owed to a default one; blank in the file means no. */
    public boolean hasDefaultFineGovernment() {
        return !defaultFineGovernment.isEmpty();
    }
}
