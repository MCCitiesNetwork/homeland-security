package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AuditEntryMenus;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailEntryMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.CriminalRecordMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * One jail history event, opened from a row of {@link JailHistoryMenu}. The event's values arrive
 * already worked out by the history screen, with the officer's name looked up.
 */
public class JailEntryMenu implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull String playerName;

    private final @NotNull JailHistoryDto entry;
    private final @NotNull Map<String, String> eventPlaceholders;
    private final @NotNull ScreenText<JailEntryMenuSettings> text;

    JailEntryMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull JailHistoryDto entry,
            @NotNull Map<String, String> eventPlaceholders
    ) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
        this.entry = entry;
        this.eventPlaceholders = Map.copyOf(eventPlaceholders);
        this.text = new ScreenText<>(plugin.getJailMenuConfigProvider().getJailEntryMenuConfig(), eventPlaceholders);
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(MenuDialogs.text(current, text.text(text.settings().entryDetailMiniMessage()))),
                List.of(),
                Arrays.asList(auditButton(current)),
                MenuDialogs.backExit(current, viewer));
    }

    /** Opens the audit search for this jailing. Left out for a viewer without the audit permission. */
    private @Nullable MenuButton auditButton(@NotNull DialogStyle style) {
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().auditButtonLabel()), null,
                viewer, HomelandSecurityPermission.AUDIT::has,
                (player, _) -> AuditEntryMenus.openForJailEntry(plugin, player, criminalRecord, playerName, entry));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new JailEntryMenu(plugin, viewer, criminalRecord, playerName, entry,
                eventPlaceholders);
    }

    /** {@link CriminalRecordMenu#mayRead}: the record's own gate, since this screen shows part of it. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return CriminalRecordMenu.mayRead(player, criminalRecord);
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }
}
