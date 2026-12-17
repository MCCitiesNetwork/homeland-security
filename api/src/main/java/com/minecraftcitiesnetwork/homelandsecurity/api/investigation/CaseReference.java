package com.minecraftcitiesnetwork.homelandsecurity.api.investigation;

import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.UUID;

/**
 * Formats an internal identifier as a case reference a player can read out loud.
 * <p>
 * Fights and attacks are keyed by UUID, and menus used to show the first eight characters of one
 * raw: {@code #8f14e45f}. That is the same information as {@code 8F14-E45F}, but the second reads
 * as a reference number rather than a leaked database key, which is the only thing a detective
 * needs it for.
 * <p>
 * The digits are unchanged from the old form, so a case reference written down before this change
 * still matches the same case after it.
 */
public final class CaseReference {

    private static final @NotNull String UNKNOWN_REFERENCE = "UNKNOWN";

    private CaseReference() {
    }

    /** Fewest characters accepted as a reference, short of which a prefix means little. */
    private static final int MINIMUM_PREFIX_LENGTH = 4;

    /** What a case with no identifier reads as. */
    public static @NotNull String unknown() {
        return UNKNOWN_REFERENCE;
    }

    /**
     * Renders {@code 8f14e45f-ceea-467a-9575-1b2c3d4e5f60} as {@code 8F14-E45F}.
     */
    public static @NotNull String of(@NotNull UUID identifier) {
        String hex = identifier.toString().replace("-", "").toUpperCase(Locale.ROOT);
        return hex.substring(0, 4) + "-" + hex.substring(4, 8);
    }

    /**
     * The reference as a player reads it on a screen or in chat: {@code #8F14-E45F}. Everything a
     * player sees names a case this way; {@link #of} stays plain for what is typed, completed,
     * searched or written to a file.
     */
    public static @NotNull String label(@NotNull UUID identifier) {
        return "#" + of(identifier);
    }

    /**
     * Whether typed input identifies this record. Accepts the reference with or without its
     * hyphen or a leading {@code #}, in any case, and any prefix of at least {@value #MINIMUM_PREFIX_LENGTH} characters -
     * so {@code A3F9} reaches {@code A3F9-C2B1} without typing all of it.
     * <p>
     * Callers must reject input matching more than one record rather than taking the first: a
     * short prefix is deliberately allowed to be ambiguous.
     */
    public static boolean matches(@NotNull UUID identifier, @NotNull String input) {
        String typed = normalise(input);
        if (typed.length() < MINIMUM_PREFIX_LENGTH) {
            return false;
        }
        return normalise(of(identifier)).startsWith(typed);
    }

    private static @NotNull String normalise(@NotNull String reference) {
        return reference.replace("#", "").replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT);
    }
}
