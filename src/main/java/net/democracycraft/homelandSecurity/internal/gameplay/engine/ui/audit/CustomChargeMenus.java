package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedEntryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedEntryMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedEntryPlaceholders;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedLevelHistoryMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Opens a custom wanted charge's detail through the existing {@link WantedEntryMenu}, so the audit
 * shows a charge in the same screen the wanted history does rather than in chat.
 * <p>
 * Its Back returns to the criminal's wanted history - the natural home of a wanted charge - so the
 * audit's own trail is dropped first to keep the two navigation worlds from tangling.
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
        // Leave the audit trail: the wanted-entry flow rebuilds its own way back.
        MenuNavigator.forget(viewer);

        WantedEntryPlaceholders text = WantedEntryPlaceholders.of(plugin, record, playerName, entry, Map.of());

        // Back goes to whichever list the charge is on, so it lands among the charges it belongs with.
        WantedLevelHistoryMenu.View view = text.outcome().outcome() == WantedChargeLedger.Outcome.OUTSTANDING
                ? WantedLevelHistoryMenu.View.OUTSTANDING
                : WantedLevelHistoryMenu.View.PAST;
        Runnable returnToList = () -> WantedLevelHistoryMenu.open(viewer, plugin, record, playerName, view, 0,
                () -> WantedLevelHistoryMenu.open(viewer, plugin, record, playerName, 0));

        WantedEntryMenu menu = new WantedEntryMenu(
                new WantedEntryMenuConfig(plugin.getWantedEntryMenuConfig(), text.placeholders(), text.fragments()),
                plugin, record, playerName, returnToList, entry, viewer);

        Dialog dialog = DialogFactory.create(menu);
        if (dialog != null) {
            viewer.showDialog(dialog);
        }
    }
}
