package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.SuspectDetailMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the case has on one suspect, opened from their row in the suspect list.
 * <p>
 * Read-only. Everything it shows arrives bound as placeholders: the suspect list sums up the
 * suspect's attacks before this screen is built.
 */
public class SuspectDetailMenu implements NavigableMenu {

    private static final int HEAD_SIZE = 32;

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull UUID suspectUniqueIdentifier;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<SuspectDetailMenuSettings> text;

    public SuspectDetailMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull UUID suspectUniqueIdentifier,
            @NotNull Map<String, String> placeholders,
            @NotNull Player viewer
    ) {
        this(plugin, suspectUniqueIdentifier, viewer, new ScreenText<>(
                plugin.getInvestigationMenuConfigProvider().getSuspectDetailMenuConfig(), placeholders));
    }

    private SuspectDetailMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull UUID suspectUniqueIdentifier,
            @NotNull Player viewer,
            @NotNull ScreenText<SuspectDetailMenuSettings> text
    ) {
        this.plugin = plugin;
        this.suspectUniqueIdentifier = suspectUniqueIdentifier;
        this.viewer = viewer;
        this.text = text;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new SuspectDetailMenu(plugin, suspectUniqueIdentifier, viewer, text);
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        return MenuDialogs.screen(
                this, current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(suspectHead(), MenuDialogs.text(current, text.text(text.settings().suspectDetailMiniMessage()))),
                List.of(),
                List.of(),
                MenuDialogs.backExit(current, viewer));
    }

    /** The suspect's head, so a detective recognises who they are looking at without reading a name. */
    private @NotNull DialogBody suspectHead() {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        head.editMeta(meta -> {
            if (meta instanceof SkullMeta skullMeta) {
                skullMeta.setPlayerProfile(Bukkit.createProfile(suspectUniqueIdentifier));
            }
        });
        return DialogBody.item(head)
                .width(HEAD_SIZE)
                .height(HEAD_SIZE)
                .showTooltip(false)
                .build();
    }
}
