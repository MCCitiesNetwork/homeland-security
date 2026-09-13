package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogInput;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedChargeRemoveMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Asks why before one wanted charge is removed, then removes it.
 * <p>
 * Removing a charge takes its points off the wanted level and its time off the next sentence, and
 * it cannot be taken back - filing it again is a new charge with a new date. So the screen says what
 * the removal costs and asks for a reason, which is stored with it.
 * <p>
 * The change goes through {@link CriminalRecord#removeCharge}, which refuses a charge that is no
 * longer outstanding. That is the re-check this dialog relies on: the charge can be removed by
 * somebody else, or answered for by a jailing, while this sits on screen.
 */
@Dialog
public class WantedChargeRemoveMenu extends HomelandSecurityMenu<WantedChargeRemoveMenuConfig> {

    private static final String REASON_INPUT = "removal_reason";

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull CriminalRecord record;
    private final @NotNull String playerName;
    private final @NotNull WantedLevelHistoryEntryDto charge;
    private final int returnPage;
    private final @NotNull Runnable historyBackAction;

    private WantedChargeRemoveMenu(
            @NotNull WantedChargeRemoveMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            @NotNull WantedLevelHistoryEntryDto charge,
            int returnPage,
            @NotNull Runnable historyBackAction
    ) {
        super(config);
        this.plugin = plugin;
        this.record = record;
        this.playerName = playerName;
        this.charge = charge;
        this.returnPage = returnPage;
        this.historyBackAction = historyBackAction;
    }

    /**
     * Shows the confirmation for one charge.
     *
     * @param viewer            who is removing it
     * @param plugin            the plugin
     * @param record            the record the charge is on
     * @param playerName        the name of the player the record belongs to
     * @param charge            the charge to remove
     * @param returnPage        the history page to return to
     * @param historyBackAction the history menu's own way back
     */
    public static void open(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            @NotNull WantedLevelHistoryEntryDto charge,
            int returnPage,
            @NotNull Runnable historyBackAction
    ) {
        int minutesPerUntimedPoint = WantedChargeLedger.minutesPerUntimedPoint(
                () -> plugin.getJailMenuConfigProvider().getJailConfirmMenuConfig());

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%reason%", charge.reason() != null && !charge.reason().isBlank()
                ? charge.reason() : "No reason recorded");
        placeholders.put("%points%", String.valueOf(charge.newWantedLevel() - charge.previousWantedLevel()));
        placeholders.put("%sentence%", DurationUtil.format(TimeUnit.MINUTES.toMillis(
                WantedChargeLedger.sentenceMinutesOf(charge, minutesPerUntimedPoint))));

        WantedChargeRemoveMenuConfig config = new WantedChargeRemoveMenuConfig(
                plugin.getWantedChargeRemoveMenuConfig(), placeholders);

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(new WantedChargeRemoveMenu(
                config, plugin, record, playerName, charge, returnPage, historyBackAction));
        if (dialog != null) {
            viewer.showDialog(dialog);
        }
    }

    @DialogBody(id = "info_text", order = 1)
    public PlainMessageDialogBody getInfoText() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getInfoText(), config.getInfoTextWidth());
    }

    @DialogInput(id = REASON_INPUT, order = 1)
    public io.papermc.paper.registry.data.dialog.input.DialogInput getReasonInput() {
        return io.papermc.paper.registry.data.dialog.input.DialogInput.text(
                REASON_INPUT,
                config.getReasonInputWidth(),
                config.getReasonInputLabel(),
                true,
                "",
                config.getReasonInputMaxLength(),
                null
        );
    }

    @DialogButton(id = "confirm", order = 1)
    public ActionButton.Builder getConfirmButton() {
        return ActionButton.builder(config.getConfirmButton())
                .width(config.getConfirmButtonWidth())
                .action(DialogAction.customClick((response, audience) -> {
                    if (!(audience instanceof Player officer)) return;
                    remove(officer, response.getText(REASON_INPUT));
                }, ClickCallback.Options.builder().build()));
    }

    @DialogButton(id = "cancel", order = 2)
    public ActionButton.Builder getCancelButton() {
        return ActionButton.builder(config.getCancelButton())
                .width(config.getCancelButtonWidth())
                .action(DialogAction.customClick((_, audience) -> {
                    if (!(audience instanceof Player viewer)) return;
                    WantedLevelHistoryMenu.open(viewer, plugin, record, playerName, returnPage, historyBackAction);
                }, ClickCallback.Options.builder().build()));
    }

    /**
     * Removes the charge through the single wanted mutation path. Runs on the main thread: the change
     * fires {@code WantedLevelChangedEvent}.
     */
    private void remove(@NotNull Player officer, @Nullable String reason) {
        // The click arrives from the client, so the permission is asked again rather than trusted to
        // the button having been shown.
        if (!HomelandSecurityPermission.WANTED_REMOVE.has(officer)) {
            return;
        }

        if (reason == null || reason.isBlank()) {
            officer.sendMessage(orFallback(config.getMissingReasonMessage(),
                    Component.text("Removing a charge needs a reason.", NamedTextColor.RED)));
            return;
        }

        boolean removed = record.removeCharge("player:" + officer.getName(), reason.trim(), charge.changeUuid());
        if (!removed) {
            officer.sendMessage(orFallback(config.getNotOutstandingMessage(),
                    Component.text("That charge is no longer outstanding.", NamedTextColor.RED)));
            return;
        }

        plugin.getPlayerRecordManager().saveCriminalRecord(record)
                .exceptionally(throwable -> {
                    Messages.send(officer, MessageKeys.WANTED_ENTRY_SAVE_FAILED, Messages.value("error", throwable.getMessage()));
                    return null;
                });

        Map<String, String> replyPlaceholders = Map.of("%wanted_level%", String.valueOf(record.getWantedLevel()));
        officer.sendMessage(orFallback(config.getRemovedMessage(replyPlaceholders),
                Component.text("Removed the charge from " + playerName + " (now "
                        + record.getWantedLevel() + ").", NamedTextColor.GREEN)));
    }

    private static @NotNull Component orFallback(@Nullable Component configured, @NotNull Component fallback) {
        return configured != null ? configured : fallback;
    }
}
