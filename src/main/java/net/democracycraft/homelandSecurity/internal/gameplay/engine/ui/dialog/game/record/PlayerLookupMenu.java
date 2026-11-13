package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.PlayerLookupMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Look Up a Player: one name box and Open File, opened from Home. The name is resolved the way
 * {@code /hs player} resolves it, off the main thread. A name that finds nobody shows the form again
 * with what was typed and a line saying so.
 */
public class PlayerLookupMenu implements NavigableMenu {

    private static final String NAME_INPUT = "name";

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    /** What is in the name box: set to what was typed before a lookup, so a refusal shows it again. */
    private @NotNull String typed;
    private final @NotNull ScreenText<PlayerLookupMenuSettings> text;

    private PlayerLookupMenu(@NotNull HomelandSecurity plugin, @NotNull Player viewer, @NotNull String typed) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.typed = typed;
        this.text = new ScreenText<>(plugin.getPlayerLookupMenuConfig(), Map.of("%player_name%", viewer.getName()));
    }

    /** Opens the form on top of the screen the viewer is on, as Home does. */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin) {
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
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        PlayerLookupMenuSettings settings = text.settings();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(),
                List.of(MenuDialogs.textBox(current, NAME_INPUT, text.text(settings.nameInputLabel()), typed,
                        settings.nameInputMaxLength())),
                List.of(MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.openLabel()), null,
                        this::open)),
                MenuDialogs.backExit(current, viewer));
    }

    private void open(@NotNull Player player, @NotNull DialogResponseView response) {
        PlayerLookupMenuSettings settings = text.settings();
        String typedName = MenuDialogs.typed(response, NAME_INPUT);
        Map<String, String> typedValue = Map.of("%name%", typedName);
        typed = typedName;
        if (typedName.isEmpty()) {
            MenuNavigator.replace(player, reopen(), StatusLine.error(text.text(settings.blankStatus(), typedValue)));
            return;
        }

        // Online match, UUID, the offline cache, then a lookup for an account never seen here. The name
        // and then the record load under one loading screen; a refusal or a failure lands on this form.
        MenuNavigator.show(plugin, player, MenuNavigator.Placement.ON_TOP,
                PlayerTargetResolver.resolve(plugin, typedName),
                target -> target == null
                        ? Opening.refused(StatusLine.error(text.text(settings.unknownStatus(), typedValue)))
                        : Opening.then(PlayerFileMenu.load(player, plugin, target.uniqueIdentifier(), target.name())));
    }
}
