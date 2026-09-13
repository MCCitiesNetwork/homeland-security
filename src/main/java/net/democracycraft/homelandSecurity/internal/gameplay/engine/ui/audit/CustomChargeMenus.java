package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedEntryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedEntryMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedLevelHistoryMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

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

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%wanted_level%", String.valueOf(entry.newWantedLevel()));
        placeholders.put("%previous_wanted_level%", String.valueOf(entry.previousWantedLevel()));
        placeholders.put("%points%", String.valueOf(entry.newWantedLevel() - entry.previousWantedLevel()));
        placeholders.put("%sentence%", DurationUtil.format(TimeUnit.MINUTES.toMillis(
                WantedChargeLedger.sentenceMinutesOf(entry, WantedChargeLedger.minutesPerUntimedPoint(
                        () -> plugin.getJailMenuConfigProvider().getJailConfirmMenuConfig())))));
        placeholders.put("%date%", DisplayValues.since(entry.changedAtEpochMs()));
        placeholders.put("%officer%", PlayerNames.displayActor(entry.actorIdentifier(), null));
        placeholders.put("%reason%", entry.reason() != null && !entry.reason().isBlank()
                ? entry.reason() : "No reason recorded");
        placeholders.put("%investigation%", "Custom charge");
        placeholders.put("%metadata%", entry.metadata() != null && !entry.metadata().isBlank()
                ? entry.metadata() : "N/A");

        WantedEntryMenu menu = new WantedEntryMenu(
                new WantedEntryMenuConfig(plugin.getWantedEntryMenuConfig(), placeholders),
                plugin, record, playerName, 0,
                () -> WantedLevelHistoryMenu.open(viewer, plugin, record, playerName, 0),
                entry, viewer);

        Dialog dialog = DialogFactory.create(menu);
        if (dialog != null) {
            viewer.showDialog(dialog);
        }
    }
}
