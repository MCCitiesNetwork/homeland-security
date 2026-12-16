package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.profile.PlayerTargetResolver;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/**
 * Look Up a Player: one name box and Open File, opened from Home. The name is resolved the way
 * {@code /hs player} resolves it, off the main thread. A name that finds nobody shows the form again
 * with what was typed and a line saying so.
 */
public class PlayerLookupMenu implements NavigableMenu {

    private static final @NotNull String NAME_INPUT = "name";

    private final @NotNull RecordHost plugin;
    private final @NotNull Player viewer;
    /** What is in the name box: set to what was typed before a lookup, so a refusal shows it again. */
    private @NotNull String typed;
    private final @NotNull ScreenText<PlayerLookupMenuSettings> text;

    private PlayerLookupMenu(@NotNull RecordHost plugin, @NotNull Player viewer, @NotNull String typed) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.typed = typed;
        this.text = new ScreenText<>(plugin.playerLookupMenuConfig(), Map.of("%player_name%", viewer.getName()));
    }

    /** Opens the form on top of the screen the viewer is on, as Home does. */
    public static void open(@NotNull Player viewer, @NotNull RecordHost plugin) {
        MenuNavigator.open(viewer, new PlayerLookupMenu(plugin, viewer, ""));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new PlayerLookupMenu(plugin, viewer, typed);
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return PlayerFileMenu.mayOpen(player);
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        PlayerLookupMenuSettings settings = text.settings();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(),
                List.of(MenuDialogs.textBox(current, NAME_INPUT, text.text(settings.nameInputLabel()), typed,
                        settings.nameInputMaxLength())),
                List.of(MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.openLabel()),
                        this::open)),
                MenuDialogs.backExit(current, viewer));
    }

    private void open(@NotNull Player player, @NotNull DialogResponseView response) {
        PlayerLookupMenuSettings settings = text.settings();
        String typedName = MenuDialogs.typed(response, NAME_INPUT, settings.nameInputMaxLength());
        Map<String, String> typedValue = Map.of("%name%", typedName);
        typed = typedName;
        if (typedName.isEmpty()) {
            MenuNavigator.replace(player, reopen(), StatusLine.error(text.text(settings.blankStatus(), typedValue)));
            return;
        }

        // Online match, UUID, the offline cache, then a lookup for an account never seen here. The name
        // and then the record load under one loading screen; a refusal or a failure lands on this form.
        MenuNavigator.show(plugin, player, MenuNavigator.Placement.ON_TOP,
                PlayerTargetResolver.resolve(plugin::accountLookups, plugin::homelandDatabase, typedName),
                target -> target.map(found -> Opening.then(
                                PlayerFileMenu.load(player, plugin, found.uniqueIdentifier(), found.name())))
                        .orElseGet(() -> Opening.refused(
                                StatusLine.error(text.text(settings.unknownStatus(), typedValue)))));
    }
}
