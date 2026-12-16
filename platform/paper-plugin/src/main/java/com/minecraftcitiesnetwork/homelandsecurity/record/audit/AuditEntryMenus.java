package com.minecraftcitiesnetwork.homelandsecurity.record.audit;

import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * The two doors into the audit menu, one per entry kind, so the entry screens do not each repeat
 * how a wanted or a jail entry resolves to its cases and custom charges. The audit opens on top of
 * the entry screen, and its Back goes to it.
 */
public final class AuditEntryMenus {

    private AuditEntryMenus() {
    }

    /** Opens the audit on top of the wanted entry screen. */
    public static void openForWantedEntry(
            @NotNull RecordHost plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            @NotNull WantedLevelHistoryEntryDto entry
    ) {
        AuditContext context = AuditRelations.forWantedEntry(plugin, record, playerName, entry);
        AuditSource source = AuditSource.wanted(entry.newWantedLevel() - entry.previousWantedLevel());
        AuditEntryMenu.open(plugin, viewer, source, context, AuditFilter.INVESTIGATION);
    }

    /**
     * Opens the audit on top of the jail entry screen. It always opens: a jailing with no charges is
     * a direct staff jailing, which the menu says with its empty notice rather than a line of chat.
     */
    public static void openForJailEntry(
            @NotNull RecordHost plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            @NotNull JailHistoryDto entry
    ) {
        AuditContext context = AuditRelations.forJailEntry(plugin, record, playerName, entry);
        AuditSource source = AuditSource.jailed(DisplayValues.dateTime(entry.eventAtEpochMs()));
        AuditEntryMenu.open(plugin, viewer, source, context, AuditFilter.INVESTIGATION);
    }
}
