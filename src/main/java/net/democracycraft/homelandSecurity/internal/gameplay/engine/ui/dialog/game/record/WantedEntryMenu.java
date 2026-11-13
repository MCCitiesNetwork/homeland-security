package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AuditEntryMenus;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedEntryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.RecordVoider;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidRefusal;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidReplies;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * One wanted point: what it was for, what it costs, who filed it and how it stands. Opened from a
 * row of either wanted points list, and from the audit.
 * <p>
 * Its actions are the audit search off the point, voiding it, and deleting it outright.
 */
public class WantedEntryMenu implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull String playerName;
    private final @NotNull WantedLevelHistoryEntryDto entry;
    private final @NotNull Map<String, String> resolvedActorNames;

    /** Worked out the first time the screen is drawn. */
    private @Nullable WantedEntryMenuConfig text;

    private WantedEntryMenu(
            @NotNull HomelandSecurity plugin,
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
            @NotNull HomelandSecurity plugin,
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
            text = new WantedEntryMenuConfig(plugin.getWantedEntryMenuConfig(), values.placeholders(),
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
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        WantedEntryMenuConfig text = text();
        boolean fromCase = entry.investigationUniqueIdentifier() != null;
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(MenuDialogs.text(current, text.entryDetail(fromCase))),
                List.of(),
                Arrays.asList(auditButton(current, text), voidButton(current, text), deleteButton(current, text)),
                MenuDialogs.backExit(current, viewer));
    }

    /** The audit search off this point: the cases it filed points for. Left out without the permission. */
    private @Nullable MenuButton auditButton(@NotNull DialogStyle current, @NotNull WantedEntryMenuConfig text) {
        return MenuDialogs.button(current, ButtonRole.OPEN, text.text(text.settings().auditLabel()), null,
                viewer, HomelandSecurityPermission.AUDIT::has,
                (player, _) -> AuditEntryMenus.openForWantedEntry(plugin, player, criminalRecord, playerName, entry));
    }

    /**
     * Voids this one point, after a confirmation that asks why. Outstanding and served points alike.
     * <p>
     * Left out without the permission, without the voider, and for a point with nothing left on the
     * record to take off. What it would take off is worked out here and handed to the confirmation.
     */
    private @Nullable MenuButton voidButton(@NotNull DialogStyle current, @NotNull WantedEntryMenuConfig text) {
        if (!HomelandSecurityPermission.VOID.has(viewer)) {
            return null;
        }
        return plugin.findRecordVoider()
                .flatMap(voider -> voider.previewCharge(criminalRecord, entry.changeUuid())
                        .map(preview -> MenuDialogs.button(current, ButtonRole.IRREVERSIBLE,
                                text.text(text.settings().voidLabel()), null,
                                (player, _) -> handleVoid(player, voider, preview))))
                .orElse(null);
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
    private @Nullable MenuButton deleteButton(@NotNull DialogStyle current, @NotNull WantedEntryMenuConfig text) {
        CaseRecordEraser eraser = plugin.findCaseRecordEraser().orElse(null);
        if (eraser == null || !HomelandSecurityPermission.ADMIN_TOOLS.has(viewer) || !entry.isCharge()
                || !CaseRecordEraser.isOnRecord(criminalRecord, entry.changeUuid())) {
            return null;
        }
        return MenuDialogs.button(current, ButtonRole.IRREVERSIBLE, text.text(text.settings().deleteLabel()), null,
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
