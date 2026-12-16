package com.minecraftcitiesnetwork.homelandsecurity.record.audit;

import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedEntryMenu;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Opens a custom wanted charge from the audit in the same screen the wanted points list opens it in.
 * It goes on top of the audit, so its Back returns there.
 */
public final class CustomChargeMenus {

    private CustomChargeMenus() {
    }

    public static void open(
            @NotNull RecordHost plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            @NotNull WantedLevelHistoryEntryDto entry
    ) {
        WantedEntryMenu.open(viewer, plugin, record, playerName, entry, Map.of());
    }
}
