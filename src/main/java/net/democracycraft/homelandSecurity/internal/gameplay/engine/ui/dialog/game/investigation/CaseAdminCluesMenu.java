package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.CaseAdminCluesMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListPage;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseAdministration;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Item Clues, opened from Case Admin: the case's item clues, the ones
 * {@code /hs admin investigation clues} hands out. Give Items does what that command does.
 */
public class CaseAdminCluesMenu extends ListScreen<ItemClue> implements SingleCaseScreen {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull String victimName;
    private final @NotNull ScreenText<CaseAdminCluesMenuSettings> text;

    private CaseAdminCluesMenu(@NotNull HomelandSecurity plugin, @NotNull MurderInvestigation investigation,
                               @NotNull String victimName, @NotNull Player viewer, @NotNull ListView view) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.investigation = investigation;
        this.victimName = victimName;
        this.text = new ScreenText<>(plugin.getInvestigationMenuConfigProvider().getCaseAdminCluesMenuConfig(),
                CaseAdminMenu.placeholders(investigation, victimName));
    }

    /** Opens Item Clues on top of Case Admin, on the first page. */
    static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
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
    protected @NotNull List<? extends @Nullable DialogBody> header(@NotNull DialogStyle style) {
        return Collections.singletonList(shown().total() == 0
                ? null
                : MenuDialogs.text(style, text.text(text.settings().infoMiniMessage())));
    }

    @Override
    protected @Nullable Component countLine(@NotNull ListPage<ItemClue> page) {
        return text.text(text.settings().countMiniMessage(), Map.of("%count%", String.valueOf(page.total())));
    }

    @Override
    protected @NotNull ListRow row(@NotNull ItemClue clue) {
        Location location = clue.getLocation();
        return ListRow.text(text.text(text.settings().rowMiniMessage(), Map.of(
                "%clue_name%", PlainTextComponentSerializer.plainText().serialize(clue.getKeyedDescribable().getName()),
                "%x%", String.valueOf(location.getBlockX()),
                "%y%", String.valueOf(location.getBlockY()),
                "%z%", String.valueOf(location.getBlockZ()))));
    }

    @Override
    protected @NotNull List<? extends @Nullable MenuButton> buttonsBelow(@NotNull DialogStyle style) {
        return Collections.singletonList(shown().total() == 0
                ? null
                : MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().giveLabel()), null,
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
                : StatusLine.ok(text.text(text.settings().givenStatus(), Map.of("%count%", String.valueOf(given))));
        MenuNavigator.replace(admin, reopen(), line);
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.getUniqueIdentifier();
    }
}
