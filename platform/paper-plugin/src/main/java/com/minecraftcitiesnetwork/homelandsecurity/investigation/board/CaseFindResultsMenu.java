package com.minecraftcitiesnetwork.homelandsecurity.investigation.board;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationTitles;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListPage;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseRole;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScreens;

/**
 * Every case on the viewer's board that names one player, as victim, suspect or detective. Opened
 * from the board's find box. A row opens its case the way the board's own list would.
 * <p>
 * The cases come from the manager's per-player indexes and are kept to those the board shows this
 * viewer, so the work is the player's cases and not the board's.
 */
public class CaseFindResultsMenu extends ListScreen<CaseFind.Entry<Investigation<?, ?>>>
        implements CaseBoardScreen {

    private final @NotNull InvestigationHost plugin;
    private final @NotNull CaseBoardContents contents;
    private final @NotNull UUID player;
    private final @NotNull String playerName;

    CaseFindResultsMenu(
            @NotNull InvestigationHost plugin,
            @NotNull Player viewer,
            @NotNull CaseBoardContents contents,
            @NotNull UUID player,
            @NotNull String playerName,
            @NotNull ListView view) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.contents = contents;
        this.player = player;
        this.playerName = playerName;
    }

    /** Whether the board holds no case naming the player, so there is nothing to list. */
    boolean holdsNothing() {
        return shown().total() == 0;
    }

    /** The same list at another view, over the same board. */
    @Override
    protected @NotNull ListScreen<CaseFind.Entry<Investigation<?, ?>>> at(@NotNull ListView view) {
        return new CaseFindResultsMenu(plugin, viewer, contents, player, playerName, view);
    }

    /** The list as it stands now, at the same view: a case that has left the board since is gone from it. */
    @Override
    public @NotNull NavigableMenu reopen() {
        return new CaseFindResultsMenu(plugin, viewer, contents.refreshed(viewer, plugin), player, playerName, view);
    }

    /** The player's cases that sit on the board, newest death first. */
    @Override
    protected @NotNull Collection<CaseFind.Entry<Investigation<?, ?>>> items() {
        return CaseFind.newestFirst(CaseFind.involving(plugin.investigationManager(), player).stream()
                .filter(entry -> contents.sectionOf(entry.item()).isPresent())
                .toList(), CaseFind.Entry::item);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return config();
    }

    /** The board's gate, since the board's find box is the way in. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return CaseBoardMenu.mayOpen(player);
    }

    @Override
    public @NotNull Component subject() {
        return config().foundSubject(playerName);
    }

    @Override
    protected @NotNull Component emptyLine() {
        return config().text(config().settings().emptyMiniMessage());
    }

    @Override
    protected @NotNull Optional<Component> countLine(@NotNull ListPage<CaseFind.Entry<Investigation<?, ?>>> page) {
        return Optional.of(config().count(page.matches()));
    }

    @Override
    protected @NotNull ListRow row(@NotNull CaseFind.Entry<Investigation<?, ?>> entry) {
        UUID caseId = entry.item().uniqueIdentifier();
        // Opened the way its section's row would, by the section it sits in now. A case that has left
        // the board since is shown as gone: the list again, without it, under a red line.
        return ListRow.button(rowLabel(entry), (clicker, _) -> CaseScreens.openById(clicker, plugin, caseId,
                contents::sectionOf, () -> StatusLine.error(config().text(config().settings().goneStatusMiniMessage()))));
    }

    private @NotNull Component rowLabel(@NotNull CaseFind.Entry<Investigation<?, ?>> entry) {
        CaseBoardMenuConfig config = config();
        Investigation<?, ?> investigation = entry.item();
        StringJoiner roles = new StringJoiner(", ");
        for (CaseRole role : CaseRole.values()) {
            if (entry.roles().contains(role)) {
                roles.add(config.roleText(role));
            }
        }
        Map<String, String> values = new LinkedHashMap<>();
        values.put("%reference%", CaseReference.label(investigation.uniqueIdentifier()));
        values.put("%title%", InvestigationTitles.display(investigation.title()));
        values.put("%roles%", roles.toString());
        // Styled inlays are composed into the row before it is parsed; bound as values their tags
        // would be shown instead of applied.
        Map<String, String> styled = Map.of(
                "%status%", DisplayValues.statusMarkup(investigation.status()),
                "%status_color%", DisplayValues.statusColorTag(investigation.status()));
        return config.foundEntry(styled, values);
    }

    private @NotNull CaseBoardMenuConfig config() {
        return plugin.caseBoardMenuConfig();
    }
}
