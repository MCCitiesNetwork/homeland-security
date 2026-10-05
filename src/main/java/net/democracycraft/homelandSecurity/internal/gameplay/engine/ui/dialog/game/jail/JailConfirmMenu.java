package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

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
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailConfirmMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.JailingEntryImp;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.RecaptureSentence;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

@Dialog
public class JailConfirmMenu extends HomelandSecurityMenu<JailConfirmMenuConfig> {

    /** Bottom of the sentence slider. The top is configured, per jail-confirm-menu.yml. */
    private static final float MINIMUM_AMOUNT = JailConfirmMenuConfig.MINIMUM_TIME_AMOUNT;

    /**
     * The units the dialog offers, largest first, with how many minutes each is worth.
     * <p>
     * Seconds are left out on purpose: the suggestion is a whole number of minutes, so minutes
     * always express it exactly and a smaller unit could only make the number bigger.
     */
    private enum SentenceUnit {
        DAYS("days", 60 * 24),
        HOURS("hours", 60),
        MINUTES("minutes", 1);

        private final @NotNull String id;
        private final int minutes;

        SentenceUnit(@NotNull String id, int minutes) {
            this.id = id;
            this.minutes = minutes;
        }
    }

    private final HomelandSecurity plugin;
    private final Player targetPlayer;
    private final Region targetJail;

    /**
     * The minutes the target's outstanding charges add up to, resolved before the menu was built;
     * drives the suggested sentence.
     */
    private final long chargedMinutes;

    /**
     * What the target goes back to serving when they are a fugitive, or null when they are not.
     * A fugitive's sentence is worked out by the plugin, so the jail time fields are not shown.
     */
    private final @Nullable RecaptureSentence recaptureSentence;

    public JailConfirmMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player targetPlayer,
            @NotNull Region targetJail,
            long chargedMinutes,
            @Nullable RecaptureSentence recaptureSentence,
            @NotNull JailConfirmMenuConfig config
    ) {
        super(config);
        this.plugin = plugin;
        this.targetPlayer = targetPlayer;
        this.targetJail = targetJail;
        this.chargedMinutes = Math.max(0L, chargedMinutes);
        this.recaptureSentence = recaptureSentence;
    }

    /**
     * The sentence the dialog opens on: the minutes the target's outstanding charges add up to,
     * expressed in the unit that says it best.
     * <p>
     * A suggestion, not a rule — the officer moves either field freely. Choosing the unit is the
     * whole job, for two reasons. It has to read naturally: four charges at fifteen minutes each is
     * <em>one hour</em>, not sixty minutes. And it has to fit: the slider stops where
     * {@code time-amount-max} says, so a sentence past that cannot be offered in minutes at all,
     * and picking minutes would silently clamp it to a fraction of the intended sentence.
     * <p>
     * So an exact fit in the largest possible unit wins; when nothing lands exactly on the slider,
     * whichever unit gets closest to the intended time does.
     */
    private record SuggestedSentence(float amount, @NotNull String unit) {

        static @NotNull SuggestedSentence of(int totalMinutes, float maximumAmount) {
            if (totalMinutes <= 0) {
                return new SuggestedSentence(MINIMUM_AMOUNT, SentenceUnit.HOURS.id);
            }

            // Exact, largest unit first: 60 minutes is 1 hour, 1440 is 1 day.
            for (SentenceUnit unit : SentenceUnit.values()) {
                if (totalMinutes % unit.minutes != 0) {
                    continue;
                }
                int value = totalMinutes / unit.minutes;
                if (value >= MINIMUM_AMOUNT && value <= maximumAmount) {
                    return new SuggestedSentence(value, unit.id);
                }
            }

            // Nothing lands exactly on the slider (1000 minutes is neither whole hours nor days, and
            // is past the slider in minutes): offer whichever unit misses by the least.
            SentenceUnit closestUnit = SentenceUnit.HOURS;
            int closestValue = (int) MINIMUM_AMOUNT;
            int smallestError = Integer.MAX_VALUE;

            for (SentenceUnit unit : SentenceUnit.values()) {
                int value = Math.clamp(Math.round(totalMinutes / (float) unit.minutes),
                        (int) MINIMUM_AMOUNT, (int) maximumAmount);
                int error = Math.abs(value * unit.minutes - totalMinutes);

                if (error < smallestError) {
                    closestUnit = unit;
                    closestValue = value;
                    smallestError = error;
                }
            }

            return new SuggestedSentence(closestValue, closestUnit.id);
        }
    }

    private @NotNull SuggestedSentence suggestedSentence() {
        return SuggestedSentence.of((int) Math.min(Integer.MAX_VALUE, chargedMinutes), maximumAmount());
    }

    /** The top of the slider, read per build so a config reload moves it without a restart. */
    private float maximumAmount() {
        return config.getTimeAmountMax();
    }

    public @NotNull Component getTitle() {
        return config.title();
    }

    @DialogBody(id = "info_text", order = 1)
    public PlainMessageDialogBody getInfoText() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getInfoText(), config.getInfoTextWidth());
    }

    /** A fugitive's sentence, worked out, in place of the jail time fields. */
    @DialogBody(id = "fugitive_return", order = 2)
    public @Nullable PlainMessageDialogBody getFugitiveReturn() {
        if (recaptureSentence == null) {
            return null;
        }
        Component line = config.getFugitiveReturn(Map.of(
                "%owed%", DurationUtil.format(recaptureSentence.owedMs()),
                "%at_large%", DurationUtil.format(recaptureSentence.atLargeMs()),
                "%total%", DurationUtil.format(recaptureSentence.totalMs())));
        return line == null
                ? null
                : io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(line, config.getInfoTextWidth());
    }

    @DialogInput(id = "jailing_reason", order = 1)
    public io.papermc.paper.registry.data.dialog.input.DialogInput getJailingReasonInput() {
        // Starts filled in from config, with the target's wanted level already resolved. It is a
        // suggestion the officer types over, not a decision made for them.
        return io.papermc.paper.registry.data.dialog.input.DialogInput.text(
                "jailing_reason",
                config.getJailingReasonInputWidth(),
                config.getJailingReasonInputLabelMiniMessage(),
                true,
                config.getAutoReason(),
                config.getJailingReasonInputMaxLength(),
                TextDialogInput.MultilineOptions.create(
                        config.getJailingReasonInputMaxLines(),
                        config.getJailingReasonMaxHeight()
                )
        );
    }

    @DialogInput(id = "time_amount", order = 2)
    public @Nullable io.papermc.paper.registry.data.dialog.input.DialogInput getTimeAmountInput() {
        if (recaptureSentence != null) {
            return null; // a fugitive's sentence is worked out, not typed
        }
        // The minimum is 1, never 0: a zero-length sentence would expire on the next serving tick
        // and wipe the wanted level, turning a misclick into an instant pardon. The initial is the
        // sentence the target's outstanding charges add up to, which the officer is free to move.
        return io.papermc.paper.registry.data.dialog.input.DialogInput.numberRange(
                        "time_amount",
                        config.getTimeAmountInputLabel(),
                        MINIMUM_AMOUNT,
                        maximumAmount()
                ).width(config.getTimeAmountInputWidth())
                .labelFormat("%s: %s")
                .initial(suggestedSentence().amount())
                .step(1.0f)
                .build();
    }

    @DialogInput(id = "time_unit", order = 3)
    public @Nullable io.papermc.paper.registry.data.dialog.input.DialogInput getTimeUnitInput() {
        if (recaptureSentence != null) {
            return null;
        }
        // Pre-selected to match the suggested amount: the two fields are one sentence, and an
        // amount of 5 next to a unit of hours means nothing if the amount meant minutes.
        String suggestedUnit = suggestedSentence().unit();

        return io.papermc.paper.registry.data.dialog.input.DialogInput.singleOption(
                "time_unit",
                config.getTimeUnitInputWidth(),
                List.of(
                        SingleOptionDialogInput.OptionEntry.create("seconds", config.getTimeUnitSecondsLabel(), suggestedUnit.equals("seconds")),
                        SingleOptionDialogInput.OptionEntry.create("minutes", config.getTimeUnitMinutesLabel(), suggestedUnit.equals("minutes")),
                        SingleOptionDialogInput.OptionEntry.create("hours", config.getTimeUnitHoursLabel(), suggestedUnit.equals("hours")),
                        SingleOptionDialogInput.OptionEntry.create("days", config.getTimeUnitDaysLabel(), suggestedUnit.equals("days"))
                ),
                config.getTimeUnitInputLabel(),
                true
        );
    }

        @DialogButton(id = "send", order = 4)
        public ActionButton.Builder getSendButton() {
            ActionButton.Builder builder = ActionButton.builder(config.getSendToJailButton())
                    .action(DialogAction.customClick((response, audience) -> {
                        if (audience instanceof Player player) {
                            // Free text typed by the officer: neutralize markup here, at the point
                            // it enters the system, so it can never be parsed as MiniMessage when
                            // it is later shown through a %reason% placeholder.
                            var reason = response.getText("jailing_reason");

                            // Absent for a fugitive, whose dialog has no time fields: the length
                            // stays zero, and jailPlayer's recapture reads no length.
                            var timeAmount = response.getFloat("time_amount");
                            var timeUnit = response.getText("time_unit");

                            // Default matches the dialog's pre-selected unit (hours); a null
                            // selection must not silently jail for a fraction of the intent.
                            long multiplier = 3600_000L;
                            if (timeUnit != null) {
                                switch (timeUnit.toLowerCase()) {
                                    case "seconds" -> multiplier = 1000L;
                                    case "minutes" -> multiplier = 60_000L;
                                    case "hours" -> multiplier = 3600_000L;
                                    case "days" -> multiplier = 86400_000L;
                                }
                            }

                            long sentenceLengthMs = 0L;
                            if (timeAmount != null) {
                                try {
                                    sentenceLengthMs = (long) (timeAmount * multiplier);
                                } catch (NumberFormatException ignored) {
                                }
                            }

                            var entry = new JailingEntryImp(
                                    player,
                                    targetPlayer,
                                    targetJail
                            );

                            var result = plugin.getJailingManager().jailPlayer(
                                    entry,
                                    reason,
                                    sentenceLengthMs
                            );

                            // Processing only ends when the jailing actually happened; on failure
                            // the officer keeps the entry and can retry without re-capturing.
                            if (result.success()) {
                                plugin.getJailProcessingManager().stopProcessing(targetPlayer);
                            } else if (!targetPlayer.isOnline()) {
                                // The only silent failure path in jailPlayer.
                                Messages.send(player, MessageKeys.JAIL_TARGET_OFFLINE, Messages.value("player", targetPlayer.getName()));
                            }

                        }
                    }, ClickCallback.Options.builder().build()));

            int w = config.getSendToJailButtonWidth();
            if (w >= 1 && w <= 1024) builder.width(w);
            return builder;
        }

    @DialogButton(id = "cancel", order = 5)
    public ActionButton.Builder getCancelButton() {
        ActionButton.Builder builder = ActionButton.builder(config.getCancelButton());
        int w = config.getCancelButtonWidth();
        if (w >= 1 && w <= 1024) builder.width(w);
        return builder;
    }
}