package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

/**
 * Why killing the victim with an attack, there and then, would have been no crime, or that it would
 * have been one.
 * <p>
 * Every reason but a crime makes the attack nobody's to answer for. Only {@link #DUEL} also keeps it
 * from opening an exchange: a duel is a fight both agreed to, and a blow struck inside one must not
 * read as the opening blow of a killing after it ended. Consent and the place protect the attacker
 * from a case; they do not make the one struck the aggressor when they answer, so whoever struck a
 * consenting player first still started it.
 */
public enum Lawfulness {

    /** A crime as it landed. An attack stored before lawfulness was kept reads as one. */
    CRIME,

    /** Between two duellists, or in the grace after their duel was interrupted. Opens no exchange. */
    DUEL,

    /** The victim had consented to being killed. */
    CONSENT,

    /** The victim was in a world or a region that opens no case. */
    PLACE,

    /**
     * Lawful, stored before the reason was kept. Read per pair of players in one fight: a duel when
     * the other side also landed such an attack, since a duel is two-sided, and consent when not.
     */
    UNKNOWN;

    /** Whether killing with the attack would have been no crime: anything but {@link #CRIME}. */
    public boolean isLawful() {
        return this != CRIME;
    }
}
