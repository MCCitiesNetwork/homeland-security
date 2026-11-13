package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager.SentenceAdjustment;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.AdjustSentenceMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileActions.Action;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.record.StaffReasons;
import net.democracycraft.homelandSecurity.internal.util.Actors;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.Failures;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Adjust Sentence: adds to, takes off or sets the time a player has left, with one typed length of
 * time. It calls what {@code /hs admin sentence} calls, and lands on the player file with the result.
 */
public class AdjustSentenceMenu extends ConfirmScreen {

    private static final String ADJUSTMENT_INPUT = "adjustment";
    private static final String DURATION_INPUT = "duration";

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
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull SentenceAdjustment adjustment,
            @NotNull String typedDuration) {
        super(plugin);
        this.viewer = viewer;
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
        this.adjustment = adjustment;
        this.typedDuration = typedDuration;
        this.text = new ScreenText<>(plugin.getAdjustSentenceMenuConfig(), Map.of(
                "%player_name%", playerName,
                "%remaining%", DurationUtil.format(
                        PlayerFileMenu.remainingMs(plugin, criminalRecord.getOwnerUniqueIdentifier()))));
    }

    /** Opens the form on top of the player file, on Add with an empty box. */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                            @NotNull CriminalRecord criminalRecord, @NotNull String playerName) {
        MenuNavigator.open(viewer, new AdjustSentenceMenu(plugin, viewer, criminalRecord, playerName,
                SentenceAdjustment.ADD, ""));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new AdjustSentenceMenu(plugin, viewer, criminalRecord, playerName, adjustment, typedDuration);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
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
    protected @NotNull List<? extends @Nullable DialogInput> inputs(@NotNull DialogStyle style) {
        AdjustSentenceMenuSettings settings = text.settings();
        return List.of(
                DialogInput.singleOption(ADJUSTMENT_INPUT, style.bodyWidth(), List.of(
                                option(SentenceAdjustment.ADD, settings.addLabel()),
                                option(SentenceAdjustment.REDUCE, settings.reduceLabel()),
                                option(SentenceAdjustment.SET, settings.setLabel())),
                        text.text(settings.adjustmentInputLabel()), true),
                MenuDialogs.textBox(style, DURATION_INPUT, text.text(settings.durationInputLabel()), typedDuration,
                        settings.durationInputMaxLength()));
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
    protected @NotNull CompletableFuture<@Nullable Outcome> act(
            @NotNull Player staff, @NotNull DialogResponseView response) {
        String chosen = response.getText(ADJUSTMENT_INPUT);
        typedDuration = MenuDialogs.typed(response, DURATION_INPUT);
        SentenceAdjustment fallback = adjustment;
        adjustment = AdjustSentenceForm.adjustmentFromId(chosen).orElse(adjustment);
        return switch (AdjustSentenceForm.check(chosen, fallback, typedDuration)) {
            case AdjustSentenceForm.Refused _ -> Outcome.refused(
                    StatusLine.error(text.text(text.settings().durationRefusedStatus()))).now();
            case AdjustSentenceForm.Ready ready -> adjust(staff, ready);
        };
    }

    /** What {@code /hs admin sentence} does once its arguments have parsed. */
    private @NotNull CompletableFuture<@Nullable Outcome> adjust(
            @NotNull Player staff, @NotNull AdjustSentenceForm.Ready ready) {
        AdjustSentenceMenuSettings settings = text.settings();
        JailingManager jailing = plugin.findJailingManager().orElse(null);
        if (jailing == null) {
            return PlayerFileMenu.notReady(plugin).now();
        }
        UUID targetId = criminalRecord.getOwnerUniqueIdentifier();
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
                    return Outcome.ok(text.text(currentMs <= 0L ? settings.endedStatus() : settings.adjustedStatus(),
                            values), PlayerFileMenu.class);
                }, mainThread(staff));
    }
}
