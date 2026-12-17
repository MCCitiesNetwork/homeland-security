package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager.SentenceAdjustment;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.TypedAmounts;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.minecraftcitiesnetwork.homelandsecurity.record.StaffReasons;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerFileActions.Action;
import com.minecraftcitiesnetwork.homelandsecurity.util.Actors;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Adjust Sentence: adds to, takes off or sets the time a player has left, with one typed length of
 * time. It calls what {@code /hs admin sentence} calls, and lands on the player file with the result.
 */
public class AdjustSentenceMenu extends ConfirmScreen {

    private static final @NotNull String ADJUSTMENT_INPUT = "adjustment";
    private static final @NotNull String DURATION_INPUT = "duration";

    /** What the adjustment list offers, and the only adjustments a click is read as. */
    private static final @NotNull List<SentenceAdjustment> OFFERED_ADJUSTMENTS = List.of(
            SentenceAdjustment.ADD, SentenceAdjustment.REDUCE, SentenceAdjustment.SET);

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull RecordHost recordHost;

    private final @NotNull Player viewer;
    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull String playerName;
    private final @NotNull ScreenText<AdjustSentenceMenuSettings> text;

    /**
     * What the form holds. A refusal shows the form again through {@link #reopen()}, so what was
     * chosen and typed on the click is kept here first.
     */
    private @NotNull SentenceAdjustment adjustment;
    private @NotNull String typedDuration;

    private AdjustSentenceMenu(
            @NotNull RecordHost plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull SentenceAdjustment adjustment,
            @NotNull String typedDuration) {
        super(plugin);
        this.recordHost = plugin;
        this.viewer = viewer;
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
        this.adjustment = adjustment;
        this.typedDuration = typedDuration;
        this.text = new ScreenText<>(plugin.adjustSentenceMenuConfig(), Map.of(
                "%player_name%", playerName,
                "%remaining%", DurationUtil.format(
                        PlayerFileMenu.remainingMs(plugin, criminalRecord.ownerUniqueIdentifier()))));
    }

    /** Opens the form on top of the player file, on Add with an empty box. */
    public static void open(@NotNull Player viewer, @NotNull RecordHost plugin,
                            @NotNull CriminalRecord criminalRecord, @NotNull String playerName) {
        MenuNavigator.open(viewer, new AdjustSentenceMenu(plugin, viewer, criminalRecord, playerName,
                SentenceAdjustment.ADD, ""));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new AdjustSentenceMenu(recordHost, viewer, criminalRecord, playerName, adjustment, typedDuration);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.text(style, text.text(text.settings().infoMiniMessage())));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.ACTION;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        return text.text(text.settings().confirmLabel());
    }

    @Override
    protected @NotNull List<? extends DialogInput> inputs(@NotNull DialogStyle style) {
        AdjustSentenceMenuSettings settings = text.settings();
        return List.of(
                DialogInput.singleOption(ADJUSTMENT_INPUT, style.bodyWidth(),
                        OFFERED_ADJUSTMENTS.stream().map(each -> option(each, labelOf(each, settings))).toList(),
                        text.text(settings.adjustmentInputLabel()), true),
                MenuDialogs.textBox(style, DURATION_INPUT, text.text(settings.durationInputLabel()), typedDuration,
                        settings.durationInputMaxLength()));
    }

    private static @NotNull String labelOf(@NotNull SentenceAdjustment option,
                                           @NotNull AdjustSentenceMenuSettings settings) {
        return switch (option) {
            case ADD -> settings.addLabel();
            case REDUCE -> settings.reduceLabel();
            case SET -> settings.setLabel();
        };
    }

    private @NotNull SingleOptionDialogInput.OptionEntry option(@NotNull SentenceAdjustment option,
                                                                @NotNull String label) {
        return SingleOptionDialogInput.OptionEntry.create(AdjustSentenceForm.idOf(option), text.text(label),
                option == adjustment);
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return PlayerFileActions.permitted(Action.ADJUST_SENTENCE, player::hasPermission);
    }

    @Override
    protected @NotNull CompletableFuture<Outcome> act(
            @NotNull Player staff, @NotNull DialogResponseView response) {
        String chosen = MenuDialogs.chosen(response, ADJUSTMENT_INPUT,
                OFFERED_ADJUSTMENTS.stream().map(AdjustSentenceForm::idOf).toList()).orElse("");
        typedDuration = MenuDialogs.typed(response, DURATION_INPUT,
                TypedAmounts.readLength(text.settings().durationInputMaxLength()));
        SentenceAdjustment fallback = adjustment;
        adjustment = AdjustSentenceForm.adjustmentFromId(chosen).orElse(adjustment);
        return switch (AdjustSentenceForm.check(chosen, fallback, typedDuration)) {
            case AdjustSentenceForm.Refused _ -> Outcome.refused(
                    StatusLine.error(text.text(text.settings().durationRefusedStatus()))).now();
            case AdjustSentenceForm.Ready ready -> adjust(staff, ready);
        };
    }

    /** What {@code /hs admin sentence} does once its arguments have parsed. */
    private @NotNull CompletableFuture<Outcome> adjust(
            @NotNull Player staff, @NotNull AdjustSentenceForm.Ready ready) {
        AdjustSentenceMenuSettings settings = text.settings();
        Optional<JailingManager> jailingFound = recordHost.findJailingManager();
        if (jailingFound.isEmpty()) {
            return PlayerFileMenu.notReady(recordHost).now();
        }
        JailingManager jailing = jailingFound.orElseThrow();
        UUID targetId = criminalRecord.ownerUniqueIdentifier();
        long previousMs = jailing.getRemainingSentenceMs(targetId).orElse(0L);
        if (previousMs <= 0L) {
            return Outcome.error(text.text(settings.notServingStatus()), PlayerFileMenu.class).now();
        }

        // Back on the main thread to read the result: the remaining time advances the sentence row as
        // it is read, which is a mutation and does not belong on a database thread.
        return jailing.adjustSentence(targetId, ready.adjustment(), ready.amountMs(),
                        Actors.identifier(staff), StaffReasons.SENTENCE_ADJUSTED)
                .handleAsync((adjusted, failure) -> {
                    if (failure != null) {
                        return Outcome.error(text.text(settings.failedStatus(),
                                Map.of("%error%", Failures.messageOf(failure))), PlayerFileMenu.class);
                    }
                    long currentMs = jailing.getRemainingSentenceMs(targetId).orElse(0L);
                    Map<String, String> values = Map.of(
                            "%from%", DurationUtil.format(previousMs),
                            "%to%", DurationUtil.format(currentMs));
                    return Outcome.ok(text.text(currentMs <= 0L ? settings.endedStatus() : settings.adjustedResult(),
                            values), PlayerFileMenu.class);
                }, mainThread(staff));
    }
}
