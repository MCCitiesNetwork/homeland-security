package net.democracycraft.homelandSecurity.internal.gameplay.record;

/**
 * The reasons a staff action records when the staff member gives none: one copy, read by the admin
 * command and by the player file screen that does the same thing, so both write the same history.
 * They are stored with the record, not shown as a line of their own.
 */
public final class StaffReasons {

    /** What {@code /hs admin wanted clear} and the file's Clear Wanted Points record. */
    public static final String WANTED_CLEARED = "Admin wanted clear";

    /** What {@code /hs admin release} and the file's Release record when no reason is typed. */
    public static final String RELEASED = "Released by staff";

    /** What {@code /hs admin sentence} and the file's Adjust Sentence record when no reason is typed. */
    public static final String SENTENCE_ADJUSTED = "Adjusted by staff";

    private StaffReasons() {
    }
}
