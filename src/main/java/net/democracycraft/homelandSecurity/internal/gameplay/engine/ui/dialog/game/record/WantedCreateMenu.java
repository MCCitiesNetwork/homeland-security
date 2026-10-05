package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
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
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Files a wanted entry by hand: {@code /wanted create <player>}.
 * <p>
 * Asks for a reason, a victim, how many minutes of jail time the charge adds to the next sentence and
 * what it is fined; every charge filed here is one wanted point. The fine is levied when the player
 * is jailed for the charge, not now. The victim is typed as a name or a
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
    private static final String SENTENCE_AMOUNT_INPUT = "wanted_sentence_amount";
    private static final String SENTENCE_UNIT_INPUT = "wanted_sentence_unit";
    private static final String FINE_AMOUNT_INPUT = "wanted_fine_amount";

    /**
     * The units a charge's jail time can be given in, with the minutes in each - the jail dialog's,
     * less seconds: a charge carries whole minutes, and a unit that cannot be stored would round the
     * officer's choice away.
     */
    private enum SentenceUnit {
        MINUTES("minutes", 1),
        HOURS("hours", 60),
        DAYS("days", 60 * 24);

        private final @NotNull String id;
        private final int minutes;

        SentenceUnit(@NotNull String id, int minutes) {
            this.id = id;
            this.minutes = minutes;
        }

        /** The picked unit, or minutes - the unit the dialog opens on - when nothing came back. */
        static @NotNull SentenceUnit byId(@Nullable String id) {
            for (SentenceUnit unit : values()) {
                if (unit.id.equals(id)) {
                    return unit;
                }
            }
            return MINUTES;
        }
    }

    /**
     * What every hand-filed charge adds to the wanted level. How serious the charge is lives in its
     * jail time, which the officer sets; the point only says the player is wanted for one more thing.
     */
    private static final int POINTS_PER_CHARGE = 1;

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
                config.getInputWidth(),
                config.getReasonLabel(),
                true,
                "",
                config.getReasonInputMaxLength(),
                TextDialogInput.MultilineOptions.create(config.getReasonInputLines(), config.getReasonInputHeight())
        );
    }

    @DialogInput(id = VICTIM_INPUT, order = 2)
    public io.papermc.paper.registry.data.dialog.input.DialogInput getVictimInput() {
        return io.papermc.paper.registry.data.dialog.input.DialogInput.text(
                VICTIM_INPUT,
                config.getInputWidth(),
                config.getVictimLabel(),
                true,
                "",
                config.getVictimInputMaxLength(),
                null
        );
    }

    @DialogInput(id = SENTENCE_AMOUNT_INPUT, order = 3)
    public io.papermc.paper.registry.data.dialog.input.DialogInput getSentenceAmountInput() {
        // From zero: a charge may add no time at all, and saying so is a choice, not a mistake. One
        // unit a notch, so any whole number of minutes, hours or days can be given exactly.
        return io.papermc.paper.registry.data.dialog.input.DialogInput.numberRange(
                        SENTENCE_AMOUNT_INPUT,
                        config.getSentenceAmountInputLabel(),
                        0.0f,
                        (float) config.getSentenceAmountMax()
                ).width(config.getInputWidth())
                .labelFormat("%s: %s")
                .initial((float) config.getSentenceAmountInitial())
                .step(1.0f)
                .build();
    }

    @DialogInput(id = SENTENCE_UNIT_INPUT, order = 4)
    public io.papermc.paper.registry.data.dialog.input.DialogInput getSentenceUnitInput() {
        // Opens on minutes, the unit sentence-amount-initial is written in.
        return io.papermc.paper.registry.data.dialog.input.DialogInput.singleOption(
                SENTENCE_UNIT_INPUT,
                config.getInputWidth(),
                List.of(
                        SingleOptionDialogInput.OptionEntry.create(SentenceUnit.MINUTES.id, config.getSentenceUnitMinutesLabel(), true),
                        SingleOptionDialogInput.OptionEntry.create(SentenceUnit.HOURS.id, config.getSentenceUnitHoursLabel(), false),
                        SingleOptionDialogInput.OptionEntry.create(SentenceUnit.DAYS.id, config.getSentenceUnitDaysLabel(), false)
                ),
                config.getSentenceUnitInputLabel(),
                true
        );
    }

    @DialogInput(id = FINE_AMOUNT_INPUT, order = 5)
    public io.papermc.paper.registry.data.dialog.input.DialogInput getFineAmountInput() {
        // From zero: most charges are served in time alone, and a fine is added on purpose.
        return io.papermc.paper.registry.data.dialog.input.DialogInput.numberRange(
                        FINE_AMOUNT_INPUT,
                        config.getFineAmountInputLabel(),
                        0.0f,
                        (float) config.getFineAmountMax()
                ).width(config.getInputWidth())
                .labelFormat("%s: %s")
                .initial((float) config.getFineAmountInitial())
                .step((float) config.getFineAmountStep())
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
                    Float sentenceAmount = response.getFloat(SENTENCE_AMOUNT_INPUT);
                    String sentenceUnit = response.getText(SENTENCE_UNIT_INPUT);
                    Float fineAmount = response.getFloat(FINE_AMOUNT_INPUT);

                    submit(officer, reason, victimInput, sentenceAmount, sentenceUnit, fineAmount);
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
    private void submit(
            @NotNull Player officer,
            @Nullable String reason,
            @Nullable String victimInput,
            @Nullable Float sentenceAmountInput,
            @Nullable String sentenceUnitInput,
            @Nullable Float fineAmountInput
    ) {
        if (reason == null || reason.isBlank()) {
            officer.sendMessage(orFallback(config.getMissingReasonMessage(),
                    Component.text("A wanted entry needs a reason.", NamedTextColor.RED)));
            return;
        }

        int amount = POINTS_PER_CHARGE;
        int sentenceAmount = Math.clamp(sentenceAmountInput == null
                        ? config.getSentenceAmountInitial() : Math.round(sentenceAmountInput),
                0, config.getSentenceAmountMax());
        int sentenceMinutes = sentenceAmount * SentenceUnit.byId(sentenceUnitInput).minutes;
        // Clamped like the time: the value comes from the client, never trust it to be in range.
        int fineAmount = Math.clamp(fineAmountInput == null
                        ? config.getFineAmountInitial() : Math.round(fineAmountInput),
                0, config.getFineAmountMax());
        long fineCents = Cents.ofWholeUnits(fineAmount);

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
                    file(officer, reason, victim, amount, sentenceMinutes, fineCents);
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
    private void file(
            @NotNull Player officer,
            @NotNull String reason,
            @NotNull PlayerTargetResolver.ResolvedTarget victim,
            int amount,
            int sentenceMinutes,
            long fineCents
    ) {
        plugin.getPlayerRecordManager().getOrCreateCriminalRecord(targetUniqueIdentifier)
                .thenAccept(record -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    record.recordWantedLevelChange(
                            "player:" + officer.getName(),
                            reason,
                            null,
                            amount,
                            victimNote(victim.name()),
                            sentenceMinutes,
                            fineCents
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
                    String sentence = DurationUtil.format(TimeUnit.MINUTES.toMillis(sentenceMinutes));
                    replyPlaceholders.put("%sentence%", sentence);
                    String fine = Cents.format(plugin.getPayoutService(), fineCents);
                    replyPlaceholders.put("%fine%", fine);
                    replyPlaceholders.put("%wanted_level%", String.valueOf(record.getWantedLevel()));

                    officer.sendMessage(orFallback(config.getCreatedMessage(replyPlaceholders),
                            Component.text("Filed a wanted entry on " + targetName + ": +" + amount
                                    + ", " + sentence + " and a " + fine + " fine (now " + record.getWantedLevel() + ").", NamedTextColor.GREEN)));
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
