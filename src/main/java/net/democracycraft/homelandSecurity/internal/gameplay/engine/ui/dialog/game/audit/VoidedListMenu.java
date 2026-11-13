package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.VoidedListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListOption;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListPage;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListQuery;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Pending;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.RecordVoid;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.RecordVoider;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidShowing;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Voided list: case voids and charge voids, oldest first, a page at a time. It opens on the voids
 * left to review; the Showing option and the find box choose what it lists, through {@link VoidShowing}.
 * Each row opens that void's review screen.
 * <p>
 * Opened by command it is the root of a trail; from the case search it sits on top of the form. A
 * void's Back returns to the page it was opened from. Everything a row shows, the players included,
 * comes from the void registry, so opening the list reads nothing from the database.
 */
public class VoidedListMenu extends ListScreen<RecordVoid> {

    /** Reviewing voids: this list, each void's screens, {@code /hs voided}, Home and Admin Search's Voided. */
    public static final HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.VOID_REVIEW;

    private static final String SHOWING = "showing";

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull RecordVoider voider;
    private final @NotNull VoidedListMenuConfig text;

    /** The names of the players the voids mention, found for the find box. Shared by every view of the list. */
    private final @NotNull Map<UUID, String> names;

    private VoidedListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull RecordVoider voider,
            @NotNull Map<UUID, String> names,
            @NotNull ListView view
    ) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.voider = voider;
        this.names = names;
        this.text = new VoidedListMenuConfig(plugin.getVoidedListMenuConfig(), plugin.getVoidHeadingConfig());
    }

    /**
     * Opens the list on its first page where {@code placement} says. Every way into review comes
     * through here. The voider is built only once the voids are loaded, after every config, so a list
     * opened earlier would show none: until then the screen asked from says the system is not ready.
     * The voider is handed on to every screen the list opens.
     */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
            @NotNull MenuNavigator.Placement placement) {
        if (!PERMISSION.has(viewer)) {
            return;
        }
        RecordVoider voider = plugin.findRecordVoider().orElse(null);
        if (voider == null) {
            MenuNavigator.notReady(plugin, viewer, placement);
            return;
        }
        MenuNavigator.show(plugin, viewer, placement, Pending.now(new VoidedListMenu(plugin, viewer, voider,
                new HashMap<>(), ListView.choosing(SHOWING, VoidShowing.OPENING.id()))));
    }

    /** The voids are read afresh on every build: one can have been reinstated or deleted meanwhile. */
    @Override
    protected @NotNull Collection<RecordVoid> items() {
        return voider.all();
    }

    @Override
    protected @NotNull ListScreen<RecordVoid> at(@NotNull ListView view) {
        return new VoidedListMenu(plugin, viewer, voider, names, view);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().emptyTextMiniMessage());
    }

    @Override
    protected @NotNull Component noMatchesLine() {
        return text.text(text.settings().noMatchesTextMiniMessage());
    }

    @Override
    protected @Nullable Component countLine(@NotNull ListPage<RecordVoid> page) {
        return text.text(text.settings().matchesTextMiniMessage(),
                Map.of("%matches%", String.valueOf(page.matches()), "%voids%", String.valueOf(page.total())));
    }

    @Override
    protected @NotNull Component findLabel() {
        return text.text(text.settings().findInputLabel());
    }

    @Override
    protected @NotNull String searchText(@NotNull RecordVoid recordVoid) {
        return VoidShowing.searchable(recordVoid, id -> names.getOrDefault(id, PlayerNames.unknownName()));
    }

    /** Every player a void mentions whose name has not been looked up, once something is typed in the find. */
    private @NotNull Set<UUID> unresolved() {
        Set<UUID> unresolved = new LinkedHashSet<>();
        if (view.find().isBlank()) {
            return unresolved;
        }
        for (RecordVoid recordVoid : voider.all()) {
            unresolved.addAll(recordVoid.criminals());
            unresolved.add(recordVoid.voidedBy());
        }
        unresolved.removeAll(names.keySet());
        return unresolved;
    }

    /**
     * Looks up the names the find reads, off the main thread, before it is matched. Only the first
     * find has any to look up. A name that cannot be found is kept as the unknown name, so it is not asked again.
     */
    @Override
    protected void showAt(@NotNull Player player, @NotNull ListScreen<RecordVoid> next) {
        replaceAfterLookup(plugin, player, next, ((VoidedListMenu) next).unresolved(), names::putAll);
    }

    @Override
    protected @NotNull List<ListOption> options() {
        return List.of(showingOption());
    }

    private @NotNull ListOption showingOption() {
        return new ListOption(SHOWING, text.text(text.settings().showingInputLabel()),
                Arrays.stream(VoidShowing.values())
                        .map(showing -> new ListOption.Choice(showing.id(), text.showingLabel(showing)))
                        .toList());
    }

    @Override
    protected @NotNull ListQuery<RecordVoid> query(@NotNull ListView view) {
        VoidShowing showing = VoidShowing.fromId(showingOption().chosen(view)).orElse(VoidShowing.OPENING);
        return showing.query(view.find(), view.page());
    }

    @Override
    protected @NotNull ListRow row(@NotNull RecordVoid recordVoid) {
        Component label = text.rowLabel(recordVoid.kind(), VoidReview.caseReference(recordVoid),
                DisplayValues.dateTime(recordVoid.voidedAtEpochMs()), recordVoid.recordsErased(), recordVoid.isUpheld());
        Component tooltip = text.rowTooltip(
                VoidReview.players(recordVoid.criminals()),
                PlayerNames.displayName(recordVoid.voidedBy()),
                recordVoid.reason(),
                recordVoid.chargesErased());
        return ListRow.button(label, (reviewer, _) -> openVoid(reviewer, recordVoid.voidUuid())).withTooltip(tooltip);
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return PERMISSION.has(player);
    }

    private void openVoid(@NotNull Player reviewer, @NotNull UUID voidUuid) {
        // The void can have been reinstated or deleted while the list sat on screen.
        voider.find(voidUuid).ifPresentOrElse(
                current -> VoidDetailMenu.open(plugin, voider, reviewer, current),
                () -> VoidReview.reportStale(voider, reviewer, voidUuid, null));
    }
}
