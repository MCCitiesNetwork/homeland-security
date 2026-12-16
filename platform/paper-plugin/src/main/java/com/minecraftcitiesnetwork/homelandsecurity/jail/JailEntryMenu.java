package com.minecraftcitiesnetwork.homelandsecurity.jail;

import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.record.audit.AuditEntryMenus;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.record.CriminalRecordMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/**
 * One jail history event, opened from a row of {@link JailHistoryMenu}. The event's values arrive
 * already worked out by the history screen, with the officer's name looked up.
 */
public class JailEntryMenu implements NavigableMenu {

    private final @NotNull JailHost plugin;
    private final @NotNull Player viewer;
    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull String playerName;

    private final @NotNull JailHistoryDto entry;
    private final @NotNull Map<String, String> eventPlaceholders;
    private final @NotNull ScreenText<JailEntryMenuSettings> text;

    JailEntryMenu(
            @NotNull JailHost plugin,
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
        this.text = new ScreenText<>(plugin.jailMenuConfigProvider().jailEntryMenuConfig(), eventPlaceholders);
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(MenuDialogs.text(current, text.text(text.settings().entryDetailMiniMessage()))),
                List.of(),
                List.of(auditButton(current)),
                MenuDialogs.backExit(current, viewer));
    }

    /** Opens the audit search for this jailing. Left out for a viewer without the audit permission. */
    private @NotNull MenuButton auditButton(@NotNull DialogStyle style) {
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().auditButtonLabel()),
                viewer, HomelandSecurityPermission.AUDIT::has,
                (player, _) -> AuditEntryMenus.openForJailEntry(plugin.recordHost(), player, criminalRecord, playerName, entry));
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
