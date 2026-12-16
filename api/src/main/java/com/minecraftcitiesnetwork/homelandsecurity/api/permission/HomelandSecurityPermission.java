package com.minecraftcitiesnetwork.homelandsecurity.api.permission;

import org.bukkit.entity.Player;
import org.bukkit.permissions.Permissible;
import org.jetbrains.annotations.NotNull;

/**
 * Enumeration of all permissions used by the HomelandSecurity plugin.
 * <p>
 * Permissions follow the format: {@code homelandsecurity.<category>.<action>}
 */
public enum HomelandSecurityPermission {

    // Core Permissions
    /**
     * Allows reloading of HomelandSecurity configuration.
     */
    CORE_RELOAD("homelandsecurity.reload"),

    /**
     * Allows use of the HomelandSecurity tool.
     */
    CORE_TOOL("homelandsecurity.tool"),

    /**
     * Allows giving the HomelandSecurity tool to others or yourself.
     */
    CORE_TOOL_GIVE("homelandsecurity.tool.give"),

    /**
     * Allows viewing your own police record.
     */
    RECORD_POLICE_SELF("homelandsecurity.record.police.self"),

    /**
     * Allows viewing your own criminal record.
     */
    RECORD_CRIMINAL_SELF("homelandsecurity.record.criminal.self"),

    /**
     * Allows viewing other players' police records.
     */
    RECORD_POLICE_OTHER("homelandsecurity.record.police.other"),

    /**
     * Allows viewing other players' criminal records.
     */
    RECORD_CRIMINAL_OTHER("homelandsecurity.record.criminal.other"),

    /**
     * Allows viewing the investigation list.
     */
    INVESTIGATION_LIST("homelandsecurity.investigation.list"),

    // Jail Permissions
    /**
     * Permission to jail a player with wanted level greater than 0.
     */
    JAIL_PLAYER("homelandsecurity.police.jail"),

    /**
     * Allows leaving a jail region through otherwise-blocked teleports while serving a sentence
     * (staff extraction). Every use is notified and logged.
     */
    JAIL_EXIT_BYPASS("homelandsecurity.jail.exit.bypass"),

    /**
     * Allows viewing your own active jail sentence via {@code /hs sentence}. Other players'
     * sentences are visible only to detectives and admins.
     */
    JAIL_SENTENCE_SELF("homelandsecurity.jail.sentence.self"),

    /**
     * Allows paying anybody's jail bail via {@code /hs bail <player>}.
     */
    JAIL_BAIL("homelandsecurity.jail.bail"),

    /**
     * Allows paying your own jail bail via {@code /hs bail}. Paying for somebody else needs
     * {@link #JAIL_BAIL}.
     */
    JAIL_BAIL_SELF("homelandsecurity.jail.bail.self"),

    /**
     * Allows turning yourself in at a police processing room, via {@code /hs surrender} or by
     * walking into one while wanted.
     */
    JAIL_SURRENDER("homelandsecurity.jail.surrender"),

    // Fine Permissions

    /**
     * Allows seeing and paying your own unpaid fines via {@code /debt} and {@code /debt pay}.
     */
    DEBT("homelandsecurity.debt"),

    /**
     * Allows seeing anybody's unpaid fines via {@code /debt <player>}.
     */
    DEBT_OTHERS("homelandsecurity.debt.others"),

    // Duel Permissions
    /**
     * Allows challenging other players to a duel and answering their challenges, via {@code /duel}.
     * A kill between two duellists opens no case.
     */
    DUEL("homelandsecurity.duel"),

    // Wanted Permissions
    /**
     * Permission to view wanted players.
     */
    WANTED_VIEW("homelandsecurity.wanted.view"),

    /**
     * Permission to create new wanted entries.
     */
    WANTED_CREATE("homelandsecurity.wanted.create"),

    /**
     * Permission to void a case or a wanted charge.
     */
    VOID("homelandsecurity.void"),

    /**
     * Permission to review voided cases and charges: open them, reinstate them and clear their records.
     */
    VOID_REVIEW("homelandsecurity.void.review"),

    // Admin Permissions
    /**
     * Permission to use admin tools.
     */
    ADMIN_TOOLS("homelandsecurity.admin.tools"),

    /**
     * Permission to add/remove investigation scanners.
     */
    ADMIN_SCANNER_MANAGE("homelandsecurity.admin.scanner.manage"),

    /**
     * Permission to jail, release and re-sentence players directly, skipping arrest and processing.
     * Held apart from the other admin nodes because it hands out and takes away punishment.
     */
    ADMIN_JAIL("homelandsecurity.admin.jail"),

    /**
     * Permission to use the processing-room guide: {@code /hs processing} opens the room list and
     * starts the compass action bar towards the chosen room.
     */
    JAIL_PROCESSING_GPS("homelandsecurity.jail.processing.gps"),

    // Role Permissions
    /**
     * Permission that defines a player as a detective.
     */
    DETECTIVE("homelandsecurity.detective"),

    /**
     * Permission that defines a player as a police officer.
     */
    OFFICER("homelandsecurity.officer"),

    // Investigation Permissions
    /**
     * Permission to override investigation access restrictions.
     * Players with this permission can view any investigation without being assigned.
     */
    INVESTIGATION_OVERRIDE("homelandsecurity.investigation.override"),

    /**
     * Allows seeing, on the case board, the open cases other detectives hold.
     * <p>
     * Deliberately narrower than {@link #INVESTIGATION_OVERRIDE}: it shows that a case is being
     * worked and by whom, never its contents, so a force can see its own load without every
     * detective reading every case. Override implies it.
     */
    INVESTIGATION_ACTIVE_ALL("homelandsecurity.investigation.active.all"),

    /**
     * Allows seeing every closed case on the board rather than only the ones you worked.
     * <p>
     * Without it a detective's history is their own. Override implies it.
     */
    INVESTIGATION_CLOSED_ALL("homelandsecurity.investigation.closed.all"),

    /**
     * Allows changing investigation status (solve/close/archive).
     */
    INVESTIGATION_STATUS("homelandsecurity.investigation.status"),

    // Emergency / Reporting Permissions
    /**
     * Allows sending emergency reports (/911).
     */
    EMERGENCY_SEND("homelandsecurity.emergency.send"),

    /**
     * Permission to view emergency reports submitted by players.
     */
    EMERGENCY_REPORT_VIEW("homelandsecurity.emergency.view"),

    // Audit Permissions
    /**
     * Permission to use the audit search: the buttons on jail and wanted entries that open the
     * related investigations and their attacks.
     */
    AUDIT("homelandsecurity.audit"),

    /**
     * Permission to use the case search command and menu ({@code /hs search}). Held apart from
     * {@link #AUDIT} so a force can grant the standalone lookup without the entry-level audit
     * buttons, or the reverse.
     */
    SEARCH("homelandsecurity.search"),

    /**
     * Permission to start, join and control fight replays ({@code /hs replay} and the replay
     * button on a case), of the cases the holder worked as a detective or took part in the fight of.
     */
    REPLAY("homelandsecurity.replay"),

    /**
     * Permission to watch the replay of any case, not only the ones the holder was part of. Opens
     * nothing without {@link #REPLAY}.
     */
    REPLAY_ANY("homelandsecurity.replay.any");


    private final @NotNull String permission;

    HomelandSecurityPermission(@NotNull String permission) {
        this.permission = permission;
    }

    /**
     * Gets the permission string.
     *
     * @return the permission node string
     */
    public @NotNull String permission() {
        return permission;
    }

    /**
     * Checks if the given permissible has this permission.
     *
     * @param permissible the permissible to check (usually a Player)
     * @return true if the permissible has this permission
     */
    public boolean has(@NotNull Permissible permissible) {
        return permissible.hasPermission(permission);
    }

    /**
     * Checks if the given player has this permission.
     *
     * @param player the player to check
     * @return true if the player has this permission
     */
    public boolean has(@NotNull Player player) {
        return player.hasPermission(permission);
    }

    @Override
    public String toString() {
        return permission;
    }

}