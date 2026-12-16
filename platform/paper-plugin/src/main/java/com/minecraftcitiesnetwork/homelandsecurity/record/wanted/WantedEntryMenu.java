package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.record.audit.AuditEntryMenus;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoider;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidRefusal;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidReplies;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordEraser;
import com.minecraftcitiesnetwork.homelandsecurity.record.CriminalRecordMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidChargeConfirmMenu;

/**
 * One wanted point: what it was for, what it costs, who filed it and how it stands. Opened from a
 * row of either wanted points list, and from the audit.
 * <p>
 * Its actions are the audit search off the point, voiding it, and deleting it outright.
 */
public class WantedEntryMenu implements NavigableMenu {

    private final @NotNull RecordHost plugin;
    private final @NotNull Player viewer;
    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull String playerName;
    private final @NotNull WantedLevelHistoryEntryDto entry;
    private final @NotNull Map<String, String> resolvedActorNames;

    /** Worked out the first time the screen is drawn. */
    private @Nullable WantedEntryMenuConfig text;

    private WantedEntryMenu(
            @NotNull RecordHost plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull WantedLevelHistoryEntryDto entry,
            @NotNull Map<String, String> resolvedActorNames
    ) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
        this.entry = entry;
        this.resolvedActorNames = resolvedActorNames;
    }

    /**
     * Opens the point on top of the screen the viewer is on.
     *
     * @param resolvedActorNames names already looked up for filers recorded by UUID; any missing one
     *                           falls back to the local profile cache
     */
    public static void open(
            @NotNull Player viewer,
            @NotNull RecordHost plugin,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull WantedLevelHistoryEntryDto entry,
            @NotNull Map<String, String> resolvedActorNames
    ) {
        MenuNavigator.open(viewer, new WantedEntryMenu(plugin, viewer, criminalRecord, playerName, entry,
                Map.copyOf(resolvedActorNames)));
    }

    private @NotNull WantedEntryMenuConfig text() {
        if (text == null) {
            WantedEntryPlaceholders values = WantedEntryPlaceholders.of(plugin, criminalRecord, playerName, entry,
                    resolvedActorNames);
            text = new WantedEntryMenuConfig(plugin.wantedEntryMenuConfig(), values.placeholders(),
                    values.fragments());
        }
        return text;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new WantedEntryMenu(plugin, viewer, criminalRecord, playerName, entry, resolvedActorNames);
    }

    /** {@link CriminalRecordMenu#mayRead}: the record's own gate, since this screen shows part of it. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return CriminalRecordMenu.mayRead(player, criminalRecord);
    }

    @Override
    public @NotNull Component subject() {
        return text().title();
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        WantedEntryMenuConfig text = text();
        boolean fromCase = entry.investigationUniqueIdentifier().isPresent();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(MenuDialogs.text(current, text.entryDetail(fromCase))),
                List.of(),
                List.of(auditButton(current, text), voidButton(current, text), deleteButton(current, text)),
                MenuDialogs.backExit(current, viewer));
    }

    /** The audit search off this point: the cases it filed points for. Left out without the permission. */
    private @NotNull MenuButton auditButton(@NotNull DialogStyle current, @NotNull WantedEntryMenuConfig text) {
        return MenuDialogs.button(current, ButtonRole.OPEN, text.text(text.settings().auditLabel()),
                viewer, HomelandSecurityPermission.AUDIT::has,
                (player, _) -> AuditEntryMenus.openForWantedEntry(plugin, player, criminalRecord, playerName, entry));
    }

    /**
     * Voids this one point, after a confirmation that asks why. Outstanding and served points alike.
     * <p>
     * Left out without the permission, without the voider, and for a point with nothing left on the
     * record to take off. What it would take off is worked out here and handed to the confirmation.
     */
    private @NotNull MenuButton voidButton(@NotNull DialogStyle current, @NotNull WantedEntryMenuConfig text) {
        if (!HomelandSecurityPermission.VOID.has(viewer)) {
            return MenuButton.none();
        }
        return plugin.findRecordVoider()
                .flatMap(voider -> voider.previewCharge(criminalRecord, entry.changeUuid())
                        .map(preview -> MenuDialogs.button(current, ButtonRole.IRREVERSIBLE,
                                text.text(text.settings().voidLabel()),
                                (player, _) -> handleVoid(player, voider, preview))))
                .orElseGet(MenuButton::none);
    }

    private void handleVoid(@NotNull Player player, @NotNull RecordVoider voider,
            @NotNull CaseRecordEraser.Preview preview) {
        // Asked again on click: that the point is still on the record. The confirmation asks for the
        // node, and the voider works out the rest once more when it runs.
        if (!CaseRecordEraser.isOnRecord(criminalRecord, entry.changeUuid())) {
            MenuNavigator.complete(player, StatusLine.error(VoidReplies.refusalText(VoidRefusal.NOTHING_TO_TAKE_OFF)));
            return;
        }

        VoidChargeConfirmMenu.open(player, plugin, voider, criminalRecord, playerName, preview, entry);
    }

    /**
     * Deletes this one charge outright, as {@code /hs admin wanted <player> delete <reason> confirm}
     * does, after a confirmation showing what the command's preview prints. Left out without the
     * admin permission, before the record eraser is ready, and for an entry that is not a charge.
     */
    private @NotNull MenuButton deleteButton(@NotNull DialogStyle current, @NotNull WantedEntryMenuConfig text) {
        Optional<CaseRecordEraser> found = plugin.findCaseRecordEraser();
        if (found.isEmpty() || !HomelandSecurityPermission.ADMIN_TOOLS.has(viewer) || !entry.isCharge()
                || !CaseRecordEraser.isOnRecord(criminalRecord, entry.changeUuid())) {
            return MenuButton.none();
        }
        CaseRecordEraser eraser = found.orElseThrow();
        return MenuDialogs.button(current, ButtonRole.IRREVERSIBLE, text.text(text.settings().deleteLabel()),
                (player, _) -> handleDelete(player, eraser));
    }

    private void handleDelete(@NotNull Player player, @NotNull CaseRecordEraser eraser) {
        // The confirmation asks for the admin node. A point taken off while this sat open is answered
        // the way Void answers it.
        if (!CaseRecordEraser.isOnRecord(criminalRecord, entry.changeUuid())) {
            MenuNavigator.complete(player, StatusLine.error(VoidReplies.refusalText(VoidRefusal.NOTHING_TO_TAKE_OFF)));
            return;
        }
        // The preview reads the record as it stands at the click, as the command's preview does.
        DeleteChargeConfirmMenu.open(player, plugin, eraser, criminalRecord, playerName, entry,
                eraser.previewCharge(criminalRecord, entry.changeUuid()));
    }
}
