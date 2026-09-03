package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit.AuditEntryMenu;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * The two doors into the audit menu, one per entry kind, so the entry screens do not each repeat
 * how a wanted or a jail entry resolves to its cases and custom charges.
 */
public final class AuditEntryMenus {

    private AuditEntryMenus() {
    }

    public static void openForWantedEntry(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            @NotNull WantedLevelHistoryEntryDto entry,
            @NotNull Runnable backAction
    ) {
        AuditContext context = AuditRelations.forWantedEntry(plugin, record, playerName, entry);
        String source = playerName + " · +" + (entry.newWantedLevel() - entry.previousWantedLevel())
                + " wanted";
        AuditEntryMenu.open(plugin, viewer, source, context, AuditFilter.INVESTIGATION, 0, backAction);
    }

    public static void openForJailEntry(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            @NotNull JailHistoryDto entry,
            @NotNull Runnable backAction
    ) {
        AuditContext context = AuditRelations.forJailEntry(plugin, record, playerName, entry);
        String source = playerName + " · " + DisplayValues.dateTime(entry.eventAtEpochMs());
        // Always opens the menu - a jailing with no charges is a direct staff jailing, which the
        // menu says with its empty notice rather than a line of chat.
        AuditEntryMenu.open(plugin, viewer, source, context, AuditFilter.INVESTIGATION, 0, backAction);
    }
}
