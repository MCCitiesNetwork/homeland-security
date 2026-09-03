package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * What a jail or wanted entry answers for, split the way the audit modes read it: the cases behind
 * its wanted charges, and the charges that had no case - manual {@code /wanted create} and admin
 * entries.
 * <ul>
 *   <li><b>A wanted entry</b> is one charge: either it names a case (its
 *       {@code investigationUniqueIdentifier}) or it is a custom charge.</li>
 *   <li><b>A jail entry</b> answers for every wanted increase filed since the criminal's previous
 *       jailing - each one either a case or a custom charge. On a timeline {@code w1 w2 jail1 w3
 *       w4 jail2}, jail2 covers w3 and w4.</li>
 * </ul>
 * An investigation id whose case no longer exists is dropped; the charge stays only when it is a
 * custom one to begin with.
 */
public final class AuditRelations {

    private AuditRelations() {
    }

    /** The context for one wanted charge: its case, or itself as a custom charge. */
    public static @NotNull AuditContext forWantedEntry(
            @NotNull HomelandSecurity plugin,
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            @NotNull WantedLevelHistoryEntryDto entry
    ) {
        List<Investigation<?, ?>> investigations = new ArrayList<>();
        List<WantedLevelHistoryEntryDto> custom = new ArrayList<>();
        classify(plugin, entry, investigations, custom);
        return new AuditContext(investigations, custom, record, playerName);
    }

    /** The context for one jailing: the charges in the window since the previous jailing. */
    public static @NotNull AuditContext forJailEntry(
            @NotNull HomelandSecurity plugin,
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            @NotNull JailHistoryDto jailEntry
    ) {
        long jailedAt = jailEntry.eventAtEpochMs();
        long previousJailedAt = previousJailAt(record, jailedAt);

        List<Investigation<?, ?>> investigations = new ArrayList<>();
        List<WantedLevelHistoryEntryDto> custom = new ArrayList<>();

        for (WantedLevelHistoryEntryDto wanted : record.getWantedLevelHistory()) {
            // A reduction is not a charge; only the increases in the window count.
            if (wanted.newWantedLevel() <= wanted.previousWantedLevel()) {
                continue;
            }
            long at = wanted.changedAtEpochMs();
            if (at > previousJailedAt && at <= jailedAt) {
                classify(plugin, wanted, investigations, custom);
            }
        }
        return new AuditContext(investigations, custom, record, playerName);
    }

    /**
     * Sorts one charge: a live case goes to the investigation list, anything without a resolvable
     * case - no id, or an id whose case is gone - is a custom charge.
     */
    private static void classify(
            @NotNull HomelandSecurity plugin,
            @NotNull WantedLevelHistoryEntryDto entry,
            @NotNull List<Investigation<?, ?>> investigations,
            @NotNull List<WantedLevelHistoryEntryDto> custom
    ) {
        if (entry.investigationUniqueIdentifier() != null) {
            Investigation<?, ?> investigation = plugin.getInvestigationManager()
                    .getInvestigation(entry.investigationUniqueIdentifier());
            if (investigation != null) {
                investigations.add(investigation);
                return;
            }
        }
        custom.add(entry);
    }

    /** When the criminal was jailed immediately before this one, or 0 (their whole history counts). */
    private static long previousJailAt(@NotNull CriminalRecord record, long thisJailAt) {
        long previous = 0L;
        for (JailHistoryDto entry : record.getJailHistory()) {
            if (entry.eventType() != JailHistoryDto.JailHistoryType.JAIL) {
                continue;
            }
            long at = entry.eventAtEpochMs();
            if (at < thisJailAt && at > previous) {
                previous = at;
            }
        }
        return previous;
    }
}
