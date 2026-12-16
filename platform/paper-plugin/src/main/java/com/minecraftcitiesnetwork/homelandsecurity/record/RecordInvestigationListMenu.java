package com.minecraftcitiesnetwork.homelandsecurity.record;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationRows;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScreens;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * The cases on a criminal or police record, a page at a time. A row opens what the record says
 * about that case. The screen is gated by the record it lists, which its opener hands it.
 */
public class RecordInvestigationListMenu extends ListScreen<Investigation<?, ?>> {

    private final @NotNull RecordHost plugin;
    private final @NotNull String playerName;
    private final @NotNull List<Investigation<?, ?>> investigations;
    private final @NotNull Predicate<Player> mayRead;
    private final @NotNull ScreenText<RecordInvestigationListMenuSettings> text;

    private RecordInvestigationListMenu(
            @NotNull RecordHost plugin,
            @NotNull Player viewer,
            @NotNull String playerName,
            @NotNull List<Investigation<?, ?>> investigations,
            @NotNull Predicate<Player> mayRead,
            @NotNull ListView view) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.playerName = playerName;
        this.investigations = investigations;
        this.mayRead = mayRead;
        this.text = new ScreenText<>(plugin.recordInvestigationListMenuConfig(), Map.of(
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
            @NotNull RecordHost plugin,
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
    protected @NotNull List<? extends DialogBody> header(@NotNull DialogStyle style) {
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
        UUID caseId = investigation.uniqueIdentifier();
        return ListRow.button(label, (player, _) -> openEntry(player, caseId));
    }

    /**
     * Opens what the record says about the case, read again: a case voided or deleted since the list
     * was drawn shows the list again under a red line.
     */
    private void openEntry(@NotNull Player player, @NotNull UUID caseId) {
        Optional<Investigation<?, ?>> investigation = plugin.investigationManager().getInvestigation(caseId);
        if (investigation.isEmpty()) {
            CaseScreens.refreshGone(player, plugin.investigationHost());
            return;
        }
        RecordInvestigationEntryMenu.open(player, plugin, investigation.orElseThrow(), playerName, mayRead);
    }
}
