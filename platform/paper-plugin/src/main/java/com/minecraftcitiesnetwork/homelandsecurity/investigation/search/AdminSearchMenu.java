package com.minecraftcitiesnetwork.homelandsecurity.investigation.search;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidedListMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidedListMenuSettings;

/**
 * The case search form: a player, by name or UUID, the search type and the resolution. Search runs
 * the query and opens the results on top of the form, so their Back returns here with the same
 * player filled in.
 */
public class AdminSearchMenu implements NavigableMenu {

    /** The node {@code /hs search} asks for, which the screens under this one share. */
    public static final @NotNull HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.SEARCH;

    private static final @NotNull String PLAYER_INPUT = "player";
    private static final @NotNull String TYPE_INPUT = "type";
    private static final @NotNull String RESOLUTION_INPUT = "resolution";

    /** What the search type list offers, and the only types a click is read as. */
    private static final @NotNull List<AdminInvestigationSearch> OFFERED_TYPES = List.of(
            AdminInvestigationSearch.SUSPECT, AdminInvestigationSearch.VICTIM, AdminInvestigationSearch.DETECTIVE);

    /** What the resolution list offers, and the only resolutions a click is read as. */
    private static final @NotNull List<AdminSearchResolution> OFFERED_RESOLUTIONS = List.of(
            AdminSearchResolution.DEFAULT, AdminSearchResolution.SELF_DEFENCE);

    private final @NotNull InvestigationHost plugin;
    private final @NotNull Player viewer;
    private final @NotNull AdminSearchMenuConfig text;

    /*
     * What the form shows. Search sets them to what was typed, so going back to the form shows it
     * again. Read and written on the main thread only.
     */
    private @NotNull AdminInvestigationSearch type;
    private @NotNull AdminSearchResolution resolution;
    private @NotNull String query;

    private AdminSearchMenu(
            @NotNull InvestigationHost plugin,
            @NotNull Player viewer,
            @NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution,
            @NotNull String query
    ) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.text = new AdminSearchMenuConfig(plugin.adminSearchMenuConfig(), Map.of());
        this.type = type;
        this.resolution = resolution;
        this.query = query;
    }

    /** Opens the form with the given type and resolution chosen, as the start of a fresh trail. */
    public static void open(
            @NotNull InvestigationHost plugin,
            @NotNull Player viewer,
            @NotNull AdminInvestigationSearch initialType,
            @NotNull AdminSearchResolution initialResolution
    ) {
        MenuNavigator.openRoot(viewer, of(plugin, viewer, initialType, initialResolution, ""));
    }

    /** The form with everything filled in. */
    static @NotNull AdminSearchMenu of(
            @NotNull InvestigationHost plugin,
            @NotNull Player viewer,
            @NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution,
            @NotNull String query
    ) {
        return new AdminSearchMenu(plugin, viewer, type, resolution, query);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return of(plugin, viewer, type, resolution, query);
    }

    /** What {@code /hs search} asks. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return PERMISSION.has(player);
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(),
                List.of(playerInput(current), typeInput(current), resolutionInput(current)),
                List.of(voidedButton(current), searchButton(current)),
                MenuDialogs.backExit(current, viewer));
    }

    private @NotNull DialogInput playerInput(@NotNull DialogStyle style) {
        return MenuDialogs.textBox(style, PLAYER_INPUT, text.text(text.settings().playerInputLabelMiniMessage()),
                query, text.settings().playerInputMaxLength());
    }

    private @NotNull DialogInput typeInput(@NotNull DialogStyle style) {
        return DialogInput.singleOption(
                TYPE_INPUT,
                style.bodyWidth(),
                OFFERED_TYPES.stream().map(this::typeOption).toList(),
                text.text(text.settings().typeInputLabelMiniMessage()),
                true
        );
    }

    private @NotNull SingleOptionDialogInput.OptionEntry typeOption(@NotNull AdminInvestigationSearch option) {
        return SingleOptionDialogInput.OptionEntry.create(option.id(), text.typeLabel(option), type == option);
    }

    private @NotNull DialogInput resolutionInput(@NotNull DialogStyle style) {
        return DialogInput.singleOption(
                RESOLUTION_INPUT,
                style.bodyWidth(),
                OFFERED_RESOLUTIONS.stream().map(this::resolutionOption).toList(),
                text.text(text.settings().resolutionInputLabelMiniMessage()),
                true
        );
    }

    private @NotNull SingleOptionDialogInput.OptionEntry resolutionOption(@NotNull AdminSearchResolution option) {
        return SingleOptionDialogInput.OptionEntry.create(option.id(), text.resolutionLabel(option), resolution == option);
    }

    private @NotNull MenuButton searchButton(@NotNull DialogStyle style) {
        return MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().searchLabel()),
                (player, response) -> search(player,
                        MenuDialogs.chosen(response, TYPE_INPUT, OFFERED_TYPES, AdminInvestigationSearch::id).orElse(type),
                        MenuDialogs.chosen(response, RESOLUTION_INPUT, OFFERED_RESOLUTIONS, AdminSearchResolution::id)
                                .orElse(AdminSearchResolution.DEFAULT),
                        MenuDialogs.typed(response, PLAYER_INPUT, text.settings().playerInputMaxLength())));
    }

    private void search(@NotNull Player admin, @NotNull AdminInvestigationSearch chosenType,
            @NotNull AdminSearchResolution chosenResolution, @NotNull String typed) {
        this.type = chosenType;
        this.resolution = chosenResolution;
        this.query = typed;

        if (query.isEmpty()) {
            MenuNavigator.replace(admin, reopen(), StatusLine.error(text.text(text.settings().noQueryStatus())));
            return;
        }
        AdminSearches.run(plugin, admin, MenuNavigator.Placement.ON_TOP, type, resolution, query);
    }

    /**
     * Opens the Voided list on top of the form. Left out for anybody without the review node, and
     * until the voids have loaded. The label lives with the list, in {@code voided-list-menu.yml}.
     */
    private @NotNull MenuButton voidedButton(@NotNull DialogStyle style) {
        if (!VoidedListMenu.PERMISSION.has(viewer) || plugin.findRecordVoider().isEmpty()) {
            return MenuButton.none();
        }
        VoidedListMenuSettings voided = plugin.voidedListMenuConfig();
        return MenuDialogs.button(style, ButtonRole.OPEN,
                new ScreenText<>(voided, Map.of()).text(voided.adminSearchButtonLabel()),
                (reviewer, _) -> VoidedListMenu.open(reviewer, plugin.recordHost(), MenuNavigator.Placement.ON_TOP));
    }
}
