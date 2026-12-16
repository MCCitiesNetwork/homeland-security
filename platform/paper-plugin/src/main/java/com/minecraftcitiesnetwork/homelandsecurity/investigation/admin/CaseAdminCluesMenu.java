package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListPage;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.SingleCaseScreen;

/**
 * Item Clues, opened from Case Admin: the case's item clues, the ones
 * {@code /hs admin investigation clues} hands out. Give Items does what that command does.
 */
public class CaseAdminCluesMenu extends ListScreen<ItemClue> implements SingleCaseScreen {

    private final @NotNull InvestigationHost plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull String victimName;
    private final @NotNull ScreenText<CaseAdminCluesMenuSettings> text;

    private CaseAdminCluesMenu(@NotNull InvestigationHost plugin, @NotNull MurderInvestigation investigation,
                               @NotNull String victimName, @NotNull Player viewer, @NotNull ListView view) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.investigation = investigation;
        this.victimName = victimName;
        this.text = new ScreenText<>(plugin.investigationMenuConfigProvider().caseAdminCluesMenuConfig(),
                CaseAdminMenu.placeholders(investigation, victimName));
    }

    /** Opens Item Clues on top of Case Admin, on the first page. */
    static void open(@NotNull Player viewer, @NotNull InvestigationHost plugin,
                     @NotNull MurderInvestigation investigation, @NotNull String victimName) {
        MenuNavigator.open(viewer, new CaseAdminCluesMenu(plugin, investigation, victimName, viewer, ListView.FIRST));
    }

    @Override
    protected @NotNull Collection<ItemClue> items() {
        return CaseAdministration.itemClues(investigation);
    }

    @Override
    protected @NotNull ListScreen<ItemClue> at(@NotNull ListView view) {
        return new CaseAdminCluesMenu(plugin, investigation, victimName, viewer, view);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().emptyMiniMessage());
    }

    /** What Give Items does, above the count. Only while there is something to give. */
    @Override
    protected @NotNull List<? extends DialogBody> header(@NotNull DialogStyle style) {
        return List.of(shown().total() == 0
                ? MenuDialogs.noLine()
                : MenuDialogs.text(style, text.text(text.settings().infoMiniMessage())));
    }

    @Override
    protected @NotNull Optional<Component> countLine(@NotNull ListPage<ItemClue> page) {
        return Optional.of(text.text(text.settings().countMiniMessage(), Map.of("%count%", String.valueOf(page.total()))));
    }

    @Override
    protected @NotNull ListRow row(@NotNull ItemClue clue) {
        Location location = clue.location();
        return ListRow.text(text.text(text.settings().rowMiniMessage(), Map.of(
                "%clue_name%", PlainTextComponentSerializer.plainText().serialize(clue.keyedDescribable().name()),
                "%x%", String.valueOf(location.getBlockX()),
                "%y%", String.valueOf(location.getBlockY()),
                "%z%", String.valueOf(location.getBlockZ()))));
    }

    @Override
    protected @NotNull List<? extends MenuButton> buttonsBelow(@NotNull DialogStyle style) {
        return List.of(shown().total() == 0
                ? MenuButton.none()
                : MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().giveLabel()),
                        (player, _) -> give(player)));
    }

    /** Lost the admin node while the screen sat open: the dialog closes. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return CaseAdminMenu.access(plugin, player, investigation).adminTools();
    }

    /** Gives the viewer a copy of every item clue on the case, as the command does. */
    private void give(@NotNull Player admin) {
        if (CaseAdminMenu.staleClick(plugin, admin, investigation, victimName)) {
            return;
        }
        int given = CaseAdministration.giveItemClues(investigation, admin);
        StatusLine line = given == 0
                ? StatusLine.error(text.text(text.settings().noneStatus()))
                : StatusLine.ok(text.text(text.settings().givenResult(), Map.of("%count%", String.valueOf(given))));
        MenuNavigator.replace(admin, reopen(), line);
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.uniqueIdentifier();
    }
}
