package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.InvestigationRows;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.RecordInvestigationListMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseScreens;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * The cases on a criminal or police record, a page at a time. A row opens what the record says
 * about that case. The screen is gated by the record it lists, which its opener hands it.
 */
public class RecordInvestigationListMenu extends ListScreen<Investigation<?, ?>> {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull String playerName;
    private final @NotNull List<Investigation<?, ?>> investigations;
    private final @NotNull Predicate<Player> mayRead;
    private final @NotNull ScreenText<RecordInvestigationListMenuSettings> text;

    private RecordInvestigationListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull String playerName,
            @NotNull List<Investigation<?, ?>> investigations,
            @NotNull Predicate<Player> mayRead,
            @NotNull ListView view) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.playerName = playerName;
        this.investigations = investigations;
        this.mayRead = mayRead;
        this.text = new ScreenText<>(plugin.getRecordInvestigationListMenuConfig(), Map.of(
                "%player_name%", playerName,
                "%investigation_count%", String.valueOf(investigations.size())));
    }

    /**
     * Opens the record's cases on top of the screen the viewer is on, at the first page.
     *
     * @param mayRead the record's own gate, such as {@code CriminalRecordMenu.mayRead} on its owner
     */
    public static void open(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull String playerName,
            @NotNull Collection<Investigation<?, ?>> investigations,
            @NotNull Predicate<Player> mayRead) {
        MenuNavigator.open(viewer, new RecordInvestigationListMenu(plugin, viewer, playerName,
                List.copyOf(investigations), mayRead, ListView.FIRST));
    }

    @Override
    protected @NotNull ListScreen<Investigation<?, ?>> at(@NotNull ListView view) {
        return new RecordInvestigationListMenu(plugin, viewer, playerName, investigations, mayRead, view);
    }

    /** The gate of the record this lists. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return mayRead.test(player);
    }

    /** The cases in the order the record holds them. */
    @Override
    protected @NotNull Collection<Investigation<?, ?>> items() {
        return investigations;
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> header(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.text(style, text.text(text.settings().playerNameMiniMessage())));
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().noInvestigationsMessageMiniMessage());
    }

    @Override
    protected @NotNull ListRow row(@NotNull Investigation<?, ?> investigation) {
        // The case name tinted with its status colour.
        Component label = InvestigationRows.label(text.settings().investigationEntryMiniMessage(), investigation);
        UUID caseId = investigation.getUniqueIdentifier();
        return ListRow.button(label, (player, _) -> openEntry(player, caseId));
    }

    /**
     * Opens what the record says about the case, read again: a case voided or deleted since the list
     * was drawn shows the list again under a red line.
     */
    private void openEntry(@NotNull Player player, @NotNull UUID caseId) {
        Investigation<?, ?> investigation = plugin.getInvestigationManager().getInvestigation(caseId);
        if (investigation == null) {
            CaseScreens.refreshGone(player, plugin);
            return;
        }
        RecordInvestigationEntryMenu.open(player, plugin, investigation, playerName, mayRead);
    }
}
