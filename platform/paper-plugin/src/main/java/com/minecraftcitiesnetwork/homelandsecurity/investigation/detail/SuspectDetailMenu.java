package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;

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

    private final @NotNull InvestigationHost plugin;
    private final @NotNull UUID suspectUniqueIdentifier;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<SuspectDetailMenuSettings> text;

    public SuspectDetailMenu(
            @NotNull InvestigationHost plugin,
            @NotNull UUID suspectUniqueIdentifier,
            @NotNull Map<String, String> placeholders,
            @NotNull Player viewer
    ) {
        this(plugin, suspectUniqueIdentifier, viewer, new ScreenText<>(
                plugin.investigationMenuConfigProvider().suspectDetailMenuConfig(), placeholders));
    }

    private SuspectDetailMenu(
            @NotNull InvestigationHost plugin,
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
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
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
