package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminInvestigationSearch;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminSearchResolution;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminSearches;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.AdminSearchMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.VoidedListMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * The case search form: a player, by name or UUID, the search type and the resolution. Search runs
 * the query and opens the results on top of the form, so their Back returns here with the same
 * player filled in.
 */
public class AdminSearchMenu implements NavigableMenu {

    /** The node {@code /hs search} asks for, which the screens under this one share. */
    public static final HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.SEARCH;

    private static final String PLAYER_INPUT = "player";
    private static final String TYPE_INPUT = "type";
    private static final String RESOLUTION_INPUT = "resolution";

    private final @NotNull HomelandSecurity plugin;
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
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull AdminInvestigationSearch type,
            @NotNull AdminSearchResolution resolution,
            @NotNull String query
    ) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.text = new AdminSearchMenuConfig(plugin.getAdminSearchMenuConfig(), Map.of());
        this.type = type;
        this.resolution = resolution;
        this.query = query;
    }

    /** Opens the form with the given type and resolution chosen, as the start of a fresh trail. */
    public static void open(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull AdminInvestigationSearch initialType,
            @NotNull AdminSearchResolution initialResolution
    ) {
        MenuNavigator.openRoot(viewer, of(plugin, viewer, initialType, initialResolution, ""));
    }

    /** The form with everything filled in. */
    static @NotNull AdminSearchMenu of(
            @NotNull HomelandSecurity plugin,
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
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(),
                List.of(playerInput(current), typeInput(current), resolutionInput(current)),
                Arrays.asList(voidedButton(current), searchButton(current)),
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
                List.of(typeOption(AdminInvestigationSearch.SUSPECT),
                        typeOption(AdminInvestigationSearch.VICTIM),
                        typeOption(AdminInvestigationSearch.DETECTIVE)),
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
                List.of(resolutionOption(AdminSearchResolution.DEFAULT),
                        resolutionOption(AdminSearchResolution.SELF_DEFENCE)),
                text.text(text.settings().resolutionInputLabelMiniMessage()),
                true
        );
    }

    private @NotNull SingleOptionDialogInput.OptionEntry resolutionOption(@NotNull AdminSearchResolution option) {
        return SingleOptionDialogInput.OptionEntry.create(option.id(), text.resolutionLabel(option), resolution == option);
    }

    private @Nullable MenuButton searchButton(@NotNull DialogStyle style) {
        return MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().searchLabel()), null,
                (player, response) -> search(player, response.getText(TYPE_INPUT), response.getText(RESOLUTION_INPUT),
                        MenuDialogs.typed(response, PLAYER_INPUT)));
    }

    private void search(@NotNull Player admin, @Nullable String typeId, @Nullable String resolutionId,
            @NotNull String typed) {
        this.type = AdminInvestigationSearch.fromId(typeId == null ? "" : typeId).orElse(type);
        this.resolution = AdminSearchResolution.fromId(resolutionId == null ? "" : resolutionId);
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
    private @Nullable MenuButton voidedButton(@NotNull DialogStyle style) {
        if (!VoidedListMenu.PERMISSION.has(viewer) || plugin.findRecordVoider().isEmpty()) {
            return null;
        }
        VoidedListMenuSettings voided = plugin.getVoidedListMenuConfig();
        return MenuDialogs.button(style, ButtonRole.OPEN,
                new ScreenText<>(voided, Map.of()).text(voided.adminSearchButtonLabel()), null,
                (reviewer, _) -> VoidedListMenu.open(reviewer, plugin, MenuNavigator.Placement.ON_TOP));
    }
}
