package com.minecraftcitiesnetwork.homelandsecurity.dialog;

import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationSection;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Says that a part of a case is locked, and how much progress the detective has towards it.
 * Opened on top of the case screen, so its exit goes back there.
 */
public class LockedFeatureNotificationDialog implements NavigableMenu {

    private final @NotNull DialogHost plugin;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<LockedFeatureNotificationDialogSettings> text;

    /**
     * @param casePlaceholders the case's placeholders, for the title
     */
    public LockedFeatureNotificationDialog(
            @NotNull DialogHost plugin,
            @NotNull InvestigationSection section,
            int currentProgress,
            int requiredProgress,
            @NotNull Player viewer,
            @NotNull Map<String, String> casePlaceholders
    ) {
        Map<String, String> placeholders = new HashMap<>(casePlaceholders);
        placeholders.put("%current-progress%", String.valueOf(currentProgress));
        placeholders.put("%required-progress%", String.valueOf(requiredProgress));
        placeholders.put("%section%", DisplayValues.section(section));
        this(plugin, viewer, new ScreenText<>(plugin.lockedFeatureNotificationDialogConfig(), placeholders));
    }

    private LockedFeatureNotificationDialog(
            @NotNull DialogHost plugin,
            @NotNull Player viewer,
            @NotNull ScreenText<LockedFeatureNotificationDialogSettings> text
    ) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.text = text;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new LockedFeatureNotificationDialog(plugin, viewer, text);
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
                List.of(MenuDialogs.text(current, text.text(text.settings().lockedLine()))),
                List.of(),
                List.of(),
                MenuDialogs.backExit(current, viewer));
    }
}
