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
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Read-only detail view of a single wanted level change, opened by clicking a row in
 * {@link WantedLevelHistoryMenu}. All entry data arrives pre-bound as placeholders in the config
 * (the actor already resolved by the history menu), so the menu itself only handles navigation:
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
    /** The change this screen details, for the audit search off it. */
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

    @DialogButton(id = "back", order = 2)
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
