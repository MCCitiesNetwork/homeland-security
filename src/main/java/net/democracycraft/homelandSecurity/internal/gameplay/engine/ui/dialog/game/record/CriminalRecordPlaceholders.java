package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * The placeholders of the criminal record screen.
 * <p>
 * Four places open that screen - the command, and the back buttons of three screens under it - and
 * each used to build this map by hand. They had already drifted apart on how the registry date was
 * written, and a new line on the screen would have had to be added four times.
 */
public final class CriminalRecordPlaceholders {

    private CriminalRecordPlaceholders() {
    }

    /**
     * @param record     the record being shown
     * @param playerName whose it is, as the viewer reads it
     * @param plugin     the plugin, for the fines owed
     * @return {@code %player_name%}, {@code %created_at%}, {@code %wanted_level%},
     *         {@code %involved_count%} and {@code %debt%}
     */
    public static @NotNull Map<String, String> of(
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            @NotNull HomelandSecurity plugin
    ) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%created_at%", DisplayValues.dateTime(record.getCreatedAtEpochMs()));
        placeholders.put("%wanted_level%", String.valueOf(record.getWantedLevel()));
        placeholders.put("%involved_count%", String.valueOf(record.getInvolvedInvestigations().size()));
        placeholders.put("%debt%", Cents.format(plugin.getPayoutService(), owed(record, plugin)));
        return placeholders;
    }

    private static long owed(@NotNull CriminalRecord record, @NotNull HomelandSecurity plugin) {
        try {
            return plugin.getFineDebts().outstandingCents(record.getOwnerUniqueIdentifier());
        } catch (IllegalStateException notLoadedYet) {
            return 0L;
        }
    }
}
