package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationTitles;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationRows;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseFind;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseRole;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScreens;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListOption;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListPage;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListQuery;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Every case on a player's file, a page at a time: as a suspect, a victim or a detective, one row
 * each. It can be narrowed to one role and found by title or reference. A row opens the case as
 * {@link CaseScreens#openById(Player, InvestigationHost, UUID, String, Predicate)} does.
 * <p>
 * The cases are read from the investigation manager's per-player indexes once for each screen, and
 * filtered in memory.
 */
public class PlayerFileCasesMenu extends ListScreen<CaseFind.Entry<Investigation<?, ?>>> {

    private static final @NotNull String ROLE = "role";

    /** The role choice that keeps every role. No role's id is this. */
    private static final @NotNull String ALL_ROLES = "all";

    private final @NotNull RecordHost plugin;
    private final @NotNull InvestigationManager cases;
    private final @NotNull UUID playerId;
    private final @NotNull String playerName;
    private final @NotNull ScreenText<PlayerFileCasesMenuSettings> text;

    private @Nullable List<CaseFind.Entry<Investigation<?, ?>>> all;

    private PlayerFileCasesMenu(
            @NotNull RecordHost plugin,
            @NotNull Player viewer,
            @NotNull InvestigationManager cases,
            @NotNull UUID playerId,
            @NotNull String playerName,
            @NotNull ListView view) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.cases = cases;
        this.playerId = playerId;
        this.playerName = playerName;
        this.text = new ScreenText<>(plugin.playerFileCasesMenuConfig(), Map.of("%player_name%", playerName));
    }

    /** Opens the cases on top of the player file, every role, at the first page. Main thread. */
    public static void open(@NotNull Player viewer, @NotNull RecordHost plugin,
                            @NotNull InvestigationManager cases, @NotNull UUID playerId, @NotNull String playerName) {
        MenuNavigator.open(viewer, new PlayerFileCasesMenu(plugin, viewer, cases, playerId, playerName, ListView.FIRST));
    }

    @Override
    protected @NotNull Collection<CaseFind.Entry<Investigation<?, ?>>> items() {
        if (all == null) {
            all = CaseFind.involving(cases, playerId);
        }
        return all;
    }

    @Override
    protected @NotNull ListScreen<CaseFind.Entry<Investigation<?, ?>>> at(@NotNull ListView view) {
        return new PlayerFileCasesMenu(plugin, viewer, cases, playerId, playerName, view);
    }

    @Override
    protected @NotNull ListQuery<CaseFind.Entry<Investigation<?, ?>>> query(@NotNull ListView view) {
        return CaseRole.fromId(view.choice(ROLE))
                .map(role -> PlayerFileCases.<Investigation<?, ?>>query(view.find(), role, view.page()))
                .orElseGet(() -> PlayerFileCases.query(view.find(), view.page()));
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().noneMiniMessage());
    }

    @Override
    protected @NotNull Component noMatchesLine() {
        return text.text(text.settings().noMatchesMiniMessage());
    }

    @Override
    protected @NotNull Optional<Component> countLine(@NotNull ListPage<CaseFind.Entry<Investigation<?, ?>>> page) {
        return Optional.of(text.text(text.settings().countLine(), Map.of(
                "%matches%", String.valueOf(page.matches()), "%total%", String.valueOf(page.total()))));
    }

    @Override
    protected @NotNull Optional<Component> findLabel() {
        return Optional.of(text.text(text.settings().findInputLabel()));
    }

    /** What the find box matches: the title and the reference. */
    @Override
    protected @NotNull String searchText(@NotNull CaseFind.Entry<Investigation<?, ?>> entry) {
        Investigation<?, ?> investigation = entry.item();
        return InvestigationTitles.display(investigation.title()) + " "
                + CaseReference.label(investigation.uniqueIdentifier());
    }

    @Override
    protected @NotNull List<ListOption> options() {
        PlayerFileCasesMenuSettings settings = text.settings();
        return List.of(new ListOption(ROLE, text.text(settings.roleInputLabel()), List.of(
                new ListOption.Choice(ALL_ROLES, text.text(settings.roleAllLabel())),
                new ListOption.Choice(CaseRole.SUSPECT.id(), text.text(settings.roleSuspectLabel())),
                new ListOption.Choice(CaseRole.VICTIM.id(), text.text(settings.roleVictimLabel())),
                new ListOption.Choice(CaseRole.DETECTIVE.id(), text.text(settings.roleDetectiveLabel())))));
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return PlayerFileMenu.mayOpen(player);
    }

    @Override
    protected @NotNull ListRow row(@NotNull CaseFind.Entry<Investigation<?, ?>> entry) {
        UUID caseId = entry.item().uniqueIdentifier();
        return ListRow.button(rowLabel(entry), (player, _) -> openCase(player, caseId));
    }

    /** The case name tinted with its status colour, then the roles it names the player in. */
    private @NotNull Component rowLabel(@NotNull CaseFind.Entry<Investigation<?, ?>> entry) {
        PlayerFileCasesMenuSettings settings = text.settings();
        Investigation<?, ?> investigation = entry.item();
        StringJoiner roles = new StringJoiner(settings.rolesSeparator());
        for (CaseRole role : CaseRole.values()) {
            if (entry.roles().contains(role)) {
                roles.add(switch (role) {
                    case SUSPECT -> settings.suspectText();
                    case VICTIM -> settings.victimText();
                    case DETECTIVE -> settings.detectiveText();
                });
            }
        }
        Map<String, String> values = new HashMap<>(InvestigationRows.values(investigation));
        values.put("%roles%", roles.toString());
        return MiniMessageUtil.parseOrPlain(
                MiniMessageUtil.composeTemplate(settings.rowMiniMessage(), InvestigationRows.styled(investigation)),
                values);
    }

    /**
     * Opens the case the way the viewer's case board would, or what the record says about it where the
     * board would show them nothing. The case is looked up again, since it can change while the screen
     * sits open.
     */
    private void openCase(@NotNull Player player, @NotNull UUID caseId) {
        CaseScreens.openById(player, plugin.investigationHost(), caseId, playerName, this::permitted);
    }
}
