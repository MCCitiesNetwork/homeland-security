package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AuditEntryMenus;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedEntryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Detail view of a single wanted level change, opened by clicking a row in
 * {@link WantedLevelHistoryMenu}. All entry data arrives pre-bound as placeholders in the config
 * (the actor already resolved by the history menu), so the menu itself only handles navigation and
 * the two actions on a charge: auditing it, and removing it.
 * <p>
 * Back rebuilds the history menu on the page the entry was opened from.
 */
@Dialog
public class WantedEntryMenu extends HomelandSecurityMenu<WantedEntryMenuConfig> {

    private final HomelandSecurity plugin;
    private final CriminalRecord criminalRecord;
    private final String playerName;
    private final int returnPage;
    /** The history menu's own origin, handed back so the rebuilt history keeps its back target. */
    private final Runnable historyBackAction;
    /** The change this screen details, for the audit search off it and for removing it. */
    private final @Nullable WantedLevelHistoryEntryDto entry;
    private final @NotNull Player viewer;

    public WantedEntryMenu(
            @NotNull WantedEntryMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            int returnPage,
            @NotNull Runnable historyBackAction,
            @Nullable WantedLevelHistoryEntryDto entry,
            @NotNull Player viewer
    ) {
        super(config);
        this.plugin = plugin;
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
        this.returnPage = returnPage;
        this.historyBackAction = historyBackAction;
        this.entry = entry;
        this.viewer = viewer;
    }

    @DialogBody(id = "entry_detail", order = 1)
    public PlainMessageDialogBody getEntryDetailBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
                config.getEntryDetail(), config.getEntryDetailWidth()
        );
    }

    /**
     * The audit search off this entry: opens the cases it filed points for. Shown only to the
     * audit permission, and only when the entry is actually here to audit - the return-null-to-
     * hide contract for an action that does not apply.
     */
    @DialogButton(id = "audit", order = 1)
    public @Nullable ActionButton.Builder getAuditButton() {
        if (entry == null || !HomelandSecurityPermission.AUDIT.has(viewer)) {
            return null;
        }
        return ActionButton.builder(config.getAuditButton())
                .width(config.getAuditButtonWidth());
    }

    @DialogButtonHandler(buttonId = "audit")
    public void handleAudit(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        if (entry == null || !HomelandSecurityPermission.AUDIT.has(player)) return;

        AuditEntryMenus.openForWantedEntry(plugin, player, criminalRecord, playerName, entry,
                () -> WantedLevelHistoryMenu.open(player, plugin, criminalRecord, playerName, returnPage, historyBackAction));
    }

    /**
     * Takes this one charge back, after a confirmation that asks why.
     * <p>
     * Hidden rather than locked: without the permission the action does not exist for this viewer,
     * and a charge a jailing already answered for, or one removed already, has nothing left to take.
     */
    @DialogButton(id = "remove", order = 2)
    public @Nullable ActionButton.Builder getRemoveButton() {
        if (!canRemove(viewer)) {
            return null;
        }
        return ActionButton.builder(config.getRemoveButton())
                .width(config.getRemoveButtonWidth());
    }

    @DialogButtonHandler(buttonId = "remove")
    public void handleRemove(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        // Re-checked on click: the charge may have been removed or answered for since this was drawn.
        if (entry == null || !canRemove(player)) return;

        WantedChargeRemoveMenu.open(player, plugin, criminalRecord, playerName, entry, returnPage, historyBackAction);
    }

    private boolean canRemove(@NotNull Player player) {
        return entry != null
                && HomelandSecurityPermission.WANTED_REMOVE.has(player)
                && WantedChargeLedger.isOutstanding(criminalRecord, entry.changeUuid());
    }

    @DialogButton(id = "back", order = 3)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        WantedLevelHistoryMenu.open(player, plugin, criminalRecord, playerName, returnPage, historyBackAction);
    }
}
