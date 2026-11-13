package net.democracycraft.homelandSecurity.internal.gameplay.record.voiding;

import org.jetbrains.annotations.NotNull;

/**
 * Why a void, or an action on one, was refused before it changed anything.
 * <p>
 * Each has one chat line in {@code messages.yml}, under {@code voided.refusal}, which
 * {@link VoidReplies} sends. {@link #description()} is the plain English the exception carries for
 * the console.
 */
public enum VoidRefusal {
    /** No reason was given. Every void says why it was made. */
    REASON_BLANK("a reason is needed"),
    /** The case is not the one in play: it was deleted, unloaded, or replaced by another copy. */
    CASE_NOT_LOADED("the case is no longer loaded"),
    /** The case was already voided as a whole. */
    ALREADY_VOIDED("the case is already voided"),
    /** The charge leaves nothing on the record to take off. */
    NOTHING_TO_TAKE_OFF("the charge has nothing left to take off"),
    /** Another void, or another action on this void, is still running. */
    IN_PROGRESS("another action on this is still running"),
    /** The void no longer exists: reinstated or deleted by somebody else. */
    NOT_VOIDED("the void no longer exists"),
    /** The void's records are already cleared, so there is nothing to run again. */
    RECORDS_ALREADY_CLEARED("the void's records are already cleared"),
    /** The void's records are not cleared yet. Clearing them comes first. */
    RECORDS_NOT_CLEARED("the void's records are not cleared yet"),
    /** A reviewer has already marked the void upheld. */
    ALREADY_UPHELD("the void is already upheld"),
    /** Only a case void has a case to delete. */
    NOT_A_CASE_VOID("only a case void has a case to delete"),
    /** The voided case's rows could not be loaded back. */
    CASE_ROWS_GONE("the voided case could not be loaded");

    private final @NotNull String description;

    VoidRefusal(@NotNull String description) {
        this.description = description;
    }

    public @NotNull String description() {
        return description;
    }
}
