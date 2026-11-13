package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationSection;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.dialog.LockedFeatureNotificationDialogSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Says that a part of a case is locked, and how much progress the detective has towards it.
 * Opened on top of the case screen, so its exit goes back there.
 */
public class LockedFeatureNotificationDialog implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<LockedFeatureNotificationDialogSettings> text;

    /**
     * @param casePlaceholders the case's placeholders, for the title
     */
    public LockedFeatureNotificationDialog(
            @NotNull HomelandSecurity plugin,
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
        this(plugin, viewer, new ScreenText<>(plugin.getLockedFeatureNotificationDialogConfig(), placeholders));
    }

    private LockedFeatureNotificationDialog(
            @NotNull HomelandSecurity plugin,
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
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        return MenuDialogs.screen(
                this, current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(MenuDialogs.text(current, text.text(text.settings().bodyText()))),
                List.of(),
                List.of(),
                MenuDialogs.backExit(current, viewer));
    }
}
