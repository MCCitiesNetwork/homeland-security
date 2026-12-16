package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Named, deterministic identities.
 * <p>
 * Derived from a name rather than random so a failure reads as {@code [ALICE, CARL]} instead of two
 * unrelatable UUIDs. The suite's headline assertion is about who a case names, so who is who has to
 * survive into the failure message.
 */
public final class Players {

    public static final UUID ALICE = named("alice");
    public static final UUID BOB = named("bob");
    public static final UUID CARL = named("carl");
    public static final UUID DANA = named("dana");
    public static final UUID EVE = named("eve");

    public static final UUID OVERWORLD = named("world-overworld");
    public static final UUID NETHER = named("world-nether");

    private Players() {
    }

    /**
     * A stable fixture identity for any name. Public so a test needing more bodies than the five
     * above - a mob, a crowd - mints them the same way rather than inlining the hash, which would
     * put a bare UUID back into the failure message this class exists to keep readable.
     */
    public static UUID named(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }

    /** The name behind a fixture UUID, for assertion messages. */
    public static String nameOf(UUID identifier) {
        if (ALICE.equals(identifier)) return "ALICE";
        if (BOB.equals(identifier)) return "BOB";
        if (CARL.equals(identifier)) return "CARL";
        if (DANA.equals(identifier)) return "DANA";
        if (EVE.equals(identifier)) return "EVE";
        for (int member = 0; member < 32; member++) {
            if (named("mob-" + member).equals(identifier)) {
                return "MOB-" + member;
            }
        }
        return String.valueOf(identifier);
    }
}
