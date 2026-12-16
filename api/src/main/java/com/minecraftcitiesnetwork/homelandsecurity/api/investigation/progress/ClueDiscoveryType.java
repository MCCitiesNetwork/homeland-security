package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress;

import org.jetbrains.annotations.NotNull;

/**
 * How a detective interacted with a clue inside a progress session.
 * <p>
 * These are distinct acts on the same clue and are tracked separately: brushing a clue out of the
 * crime scene does not analyze it, and analyzing an item clue with the investigation scanner does
 * not require having brushed it.
 */
public enum ClueDiscoveryType {

    /** Uncovered at the crime scene with the brush. */
    BRUSHED("BRUSHED"),

    /** Analyzed with the investigation scanner. */
    SCANNED("SCANNED");

    private final @NotNull String id;

    ClueDiscoveryType(@NotNull String id) {
        this.id = id;
    }

    /**
     * Gets the discriminator stored in the database.
     *
     * @return the persisted identifier
     */
    public @NotNull String id() {
        return id;
    }
}
