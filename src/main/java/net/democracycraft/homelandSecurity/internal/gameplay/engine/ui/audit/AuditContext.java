package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit;

import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Everything an audit menu draws its modes from: the cases a jail or wanted entry answers for,
 * the custom wanted charges filed by hand for it, and the record they belong to.
 * <p>
 * Carried whole so each {@link AuditFilter} reads the slice it needs without re-querying, and so a
 * new filter has a place to find its data.
 *
 * @param investigations the related cases - the source of the investigation and attack modes
 * @param customEntries  the wanted charges with no case behind them - manual {@code /wanted
 *                       create} and admin entries - the source of the custom mode
 * @param record         the criminal record the entries belong to
 * @param playerName     the criminal's display name
 */
public record AuditContext(
        @NotNull List<Investigation<?, ?>> investigations,
        @NotNull List<WantedLevelHistoryEntryDto> customEntries,
        @NotNull CriminalRecord record,
        @NotNull String playerName
) {
}
