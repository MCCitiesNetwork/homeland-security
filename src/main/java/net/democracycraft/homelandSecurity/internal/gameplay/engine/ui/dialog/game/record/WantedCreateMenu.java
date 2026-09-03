package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogInput;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedCreateMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Files a wanted entry by hand: {@code /wanted create <player>}.
 * <p>
 * Asks for a reason, a victim and how many wanted points to add. The victim is typed as a name or a
 * UUID - both work, and a name is what anyone will actually type - and is <em>resolved to a real
 * account</em> before anything is written: an entry naming somebody who does not exist is worse than
 * no entry, because it reads as evidence.
 * <p>
 * The change goes through {@link CriminalRecord#recordWantedLevelChange}, the single wanted mutation
 * path, so a hand-filed entry is ledgered, fires the same event and is shown by the same history
 * screens as one awarded by a solved case.
 */
@Dialog
public class WantedCreateMenu extends HomelandSecurityMenu<WantedCreateMenuConfig> {

    private static final String REASON_INPUT = "wanted_reason";
    private static final String VICTIM_INPUT = "wanted_victim";
    private static final String POINTS_INPUT = "wanted_points";

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull UUID targetUniqueIdentifier;
    private final @NotNull String targetName;

    public WantedCreateMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull UUID targetUniqueIdentifier,
            @NotNull String targetName,
            @NotNull WantedCreateMenuConfig config
    ) {
        super(config);
        this.plugin = plugin;
        this.targetUniqueIdentifier = targetUniqueIdentifier;
        this.targetName = targetName;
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

    @DialogInput(id = VICTIM_INPUT, order = 2)
    public io.papermc.paper.registry.data.dialog.input.DialogInput getVictimInput() {
        return io.papermc.paper.registry.data.dialog.input.DialogInput.text(
                VICTIM_INPUT,
                config.getVictimInputWidth(),
                config.getVictimInputLabel(),
                true,
                "",
                config.getVictimInputMaxLength(),
                null
        );
    }

    @DialogInput(id = POINTS_INPUT, order = 3)
    public io.papermc.paper.registry.data.dialog.input.DialogInput getPointsInput() {
        int minimum = config.getPointsMinimum();
        int maximum = config.getPointsMaximum();

        return io.papermc.paper.registry.data.dialog.input.DialogInput.numberRange(
                        POINTS_INPUT,
                        config.getPointsInputLabel(),
                        minimum,
                        maximum
                ).width(config.getPointsInputWidth())
                .labelFormat("%s: %s")
                .initial((float) minimum)
                .step(1.0f)
                .build();
    }

    @DialogButton(id = "confirm", order = 1)
    public ActionButton.Builder getConfirmButton() {
        return ActionButton.builder(config.getConfirmButton())
                .width(config.getConfirmButtonWidth())
                .action(DialogAction.customClick((response, audience) -> {
                    if (!(audience instanceof Player officer)) return;

                    // Free text typed by an officer. It needs no neutralizing here: a placeholder
                    // binds its value as literal text, so it cannot be parsed as MiniMessage
                    // wherever it is later shown.
                    String reason = response.getText(REASON_INPUT);
                    String victimInput = response.getText(VICTIM_INPUT);
                    Float points = response.getFloat(POINTS_INPUT);

                    submit(officer, reason, victimInput, points);
                }, ClickCallback.Options.builder().build()));
    }

    @DialogButton(id = "cancel", order = 2)
    public ActionButton.Builder getCancelButton() {
        return ActionButton.builder(config.getCancelButton())
                .width(config.getCancelButtonWidth());
    }

    /**
     * Validates the form and files the entry.
     */
    private void submit(@NotNull Player officer, @Nullable String reason, @Nullable String victimInput, @Nullable Float points) {
        if (reason == null || reason.isBlank()) {
            officer.sendMessage(orFallback(config.getMissingReasonMessage(),
                    Component.text("A wanted entry needs a reason.", NamedTextColor.RED)));
            return;
        }

        int amount = Math.clamp(points == null ? config.getPointsMinimum() : Math.round(points),
                config.getPointsMinimum(), config.getPointsMaximum());

        if (victimInput == null || victimInput.isBlank()) {
            officer.sendMessage(unknownVictimMessage(""));
            return;
        }

        // Resolved before anything is written: an entry naming an account that does not exist would
        // sit in a criminal record looking like a fact.
        PlayerTargetResolver.resolve(plugin, victimInput.trim())
                .thenAccept(victim -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!officer.isOnline()) {
                        return;
                    }
                    if (victim == null) {
                        officer.sendMessage(unknownVictimMessage(victimInput.trim()));
                        return;
                    }
                    file(officer, reason, victim, amount);
                }))
                .exceptionally(throwable -> {
                    plugin.getServer().getScheduler().runTask(plugin, () -> officer.sendMessage(
                            Component.text("Could not check that victim: " + throwable.getMessage(), NamedTextColor.RED)));
                    return null;
                });
    }

    /**
     * Writes the entry through the single wanted mutation path. Runs on the main thread: the change
     * fires {@code WantedLevelChangedEvent}.
     */
    private void file(@NotNull Player officer, @NotNull String reason, @NotNull PlayerTargetResolver.ResolvedTarget victim, int amount) {
        plugin.getPlayerRecordManager().getOrCreateCriminalRecord(targetUniqueIdentifier)
                .thenAccept(record -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    record.recordWantedLevelChange(
                            "player:" + officer.getName(),
                            reason,
                            null,
                            amount,
                            victimNote(victim.name())
                    );

                    plugin.getPlayerRecordManager().saveCriminalRecord(record)
                            .exceptionally(throwable -> {
                                Messages.send(officer, MessageKeys.WANTED_ENTRY_SAVE_FAILED, Messages.value("error", throwable.getMessage()));
                                return null;
                            });

                    if (!officer.isOnline()) {
                        return;
                    }

                    Map<String, String> replyPlaceholders = new HashMap<>();
                    replyPlaceholders.put("%victim_name%", victim.name());
                    replyPlaceholders.put("%amount%", String.valueOf(amount));
                    replyPlaceholders.put("%wanted_level%", String.valueOf(record.getWantedLevel()));

                    officer.sendMessage(orFallback(config.getCreatedMessage(replyPlaceholders),
                            Component.text("Filed a wanted entry on " + targetName + ": +" + amount
                                    + " (now " + record.getWantedLevel() + ").", NamedTextColor.GREEN)));
                }))
                .exceptionally(throwable -> {
                    plugin.getServer().getScheduler().runTask(plugin, () -> officer.sendMessage(
                            Component.text("Could not load the criminal record of " + targetName + ": "
                                    + throwable.getMessage(), NamedTextColor.RED)));
                    return null;
                });
    }

    /**
     * The note stored on the ledger entry, shown by the history screens through
     * {@code %metadata%}.
     * <p>
     * A readable, labeled line rather than structured data: an entry's metadata is not always a
     * victim - a case-solved award has none, a future kind of entry may record something else
     * entirely - so the field carries its own label and the screens can print it as it is instead of
     * having to know what shape today's entries happen to use.
     * <p>
     * The resolved account name is stored, not the identifier: this is text somebody reads.
     */
    static @NotNull String victimNote(@NotNull String victimName) {
        return "Victim: " + victimName;
    }

    private @NotNull Component unknownVictimMessage(@NotNull String typed) {
        Component configured = config.getUnknownVictimMessage(Map.of("%victim_name%", typed));
        return orFallback(configured, Component.text(
                "No account matches '" + typed + "'. The victim has to be a real player.", NamedTextColor.RED));
    }

    private static @NotNull Component orFallback(@Nullable Component configured, @NotNull Component fallback) {
        return configured != null ? configured : fallback;
    }
}
