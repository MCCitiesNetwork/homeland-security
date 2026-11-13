package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedEntryMenu;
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
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            @NotNull WantedLevelHistoryEntryDto entry
    ) {
        WantedEntryMenu.open(viewer, plugin, record, playerName, entry, Map.of());
    }
}
