package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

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
            @NotNull RecordHost plugin
    ) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%created_at%", DisplayValues.dateTime(record.createdAtEpochMs()));
        placeholders.put("%wanted_level%", String.valueOf(record.wantedLevel()));
        placeholders.put("%involved_count%", String.valueOf(record.involvedInvestigations().size()));
        placeholders.put("%debt%", Cents.format(plugin.payoutService(), owedBy(plugin, record.ownerUniqueIdentifier())));
        return placeholders;
    }

    /**
     * What {@code playerId} still owes in cents; 0 when they owe nothing or fines are not running.
     * The record screens, the player file and Home show it, and none of them needs the fine screens' host for it.
     */
    public static long owedBy(@NotNull RecordHost plugin, @NotNull UUID playerId) {
        return plugin.findFineDebts().map(debts -> debts.outstandingCents(playerId)).orElse(0L);
    }
}
