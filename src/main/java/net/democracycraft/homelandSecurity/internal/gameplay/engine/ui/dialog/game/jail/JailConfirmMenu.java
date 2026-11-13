package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailResult;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailConfirmMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form.Parsed;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form.TypedAmounts;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.Jailers;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.JailingEntryImp;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.RecaptureSentence;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The jailing form: names the suspect and the jail, and asks for the reason and the jail time.
 * <p>
 * The reason starts filled in from the charges. The time starts at what the outstanding charges add
 * up to. A fugitive goes back to the sentence they escaped, which the plugin works out, so their form
 * has no time box.
 */
public class JailConfirmMenu extends ConfirmScreen {

    private static final String REASON_KEY = "jailing_reason";
    private static final String TIME_KEY = "jail_time";

    /** Most characters the jail time box accepts. */
    private static final int TIME_MAX_LENGTH = 32;

    /**
     * What the form's boxes hold.
     *
     * @param reason the reason box
     * @param time   the jail time box
     */
    private record Typed(@NotNull String reason, @NotNull String time) {
    }

    private final @NotNull Player targetPlayer;
    private final @NotNull Region targetJail;
    private final int wantedLevel;

    /** The minutes the target's outstanding charges add up to. */
    private final long chargedMinutes;

    private final @NotNull List<String> outstandingReasons;

    /**
     * What the target goes back to serving when they are a fugitive, or null when they are not.
     */
    private final @Nullable RecaptureSentence recaptureSentence;

    private final @NotNull Map<String, String> placeholders;
    private final @NotNull ScreenText<JailConfirmMenuSettings> text;

    /**
     * What the boxes hold. A refusal shows the form again through {@link #reopen()}, so what was
     * typed on the click is kept here first. Null shows the pre-filled text.
     */
    private @Nullable Typed typed;

    private JailConfirmMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player targetPlayer,
            @NotNull Region targetJail,
            int wantedLevel,
            long chargedMinutes,
            @NotNull List<String> outstandingReasons,
            @Nullable RecaptureSentence recaptureSentence,
            @Nullable Typed typed
    ) {
        super(plugin);
        this.targetPlayer = targetPlayer;
        this.targetJail = targetJail;
        this.wantedLevel = wantedLevel;
        this.chargedMinutes = Math.max(0L, chargedMinutes);
        this.outstandingReasons = List.copyOf(outstandingReasons);
        this.recaptureSentence = recaptureSentence;
        this.typed = typed;
        JailConfirmMenuSettings settings = plugin.getJailMenuConfigProvider().getJailConfirmMenuConfig();
        this.placeholders = Map.of(
                "%player_name%", targetPlayer.getName(),
                "%jail_name%", targetJail.getIdentifier(),
                "%wanted_level%", String.valueOf(wantedLevel),
                "%wanted_reasons%", settings.formatWantedReasons(outstandingReasons));
        this.text = new ScreenText<>(settings, placeholders);
    }

    /**
     * The form as it first opens.
     *
     * @param chargedMinutes     the minutes the target's outstanding charges add up to
     * @param outstandingReasons the reasons they still answer for, oldest first
     * @param recaptureSentence  what a fugitive goes back to serving, or null when they are not one
     */
    static @NotNull JailConfirmMenu of(
            @NotNull HomelandSecurity plugin,
            @NotNull Player targetPlayer,
            @NotNull Region targetJail,
            int wantedLevel,
            long chargedMinutes,
            @NotNull List<String> outstandingReasons,
            @Nullable RecaptureSentence recaptureSentence
    ) {
        return new JailConfirmMenu(plugin, targetPlayer, targetJail, wantedLevel, chargedMinutes,
                outstandingReasons, recaptureSentence, null);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new JailConfirmMenu(plugin, targetPlayer, targetJail, wantedLevel, chargedMinutes,
                outstandingReasons, recaptureSentence, typed);
    }

    /** Only somebody who may jail sends the form: a node taken away while it sits open stops it. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return Jailers.mayJail(player);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
        return Arrays.asList(
                MenuDialogs.text(style, text.text(text.settings().summaryText())),
                MenuDialogs.text(style, fugitiveReturn()));
    }

    /** A fugitive's sentence, worked out, in place of the jail time box. Blank shows nothing. */
    private @Nullable Component fugitiveReturn() {
        String template = text.settings().fugitiveReturnMiniMessage();
        if (recaptureSentence == null || template == null || template.isBlank()) {
            return null;
        }
        return text.text(template, Map.of(
                "%owed%", DurationUtil.format(recaptureSentence.owedMs()),
                "%at_large%", DurationUtil.format(recaptureSentence.atLargeMs()),
                "%total%", DurationUtil.format(recaptureSentence.totalMs())));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.ACTION;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        return text.text(text.settings().sendButtonLabel());
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogInput> inputs(@NotNull DialogStyle style) {
        JailConfirmMenuSettings settings = text.settings();
        String reason = typed == null ? autoReason() : typed.reason();
        DialogInput reasonBox = MenuDialogs.textBox(style, REASON_KEY, text.text(settings.reasonInputLabel()),
                reason, settings.jailingReasonInputMaxLength(),
                TextDialogInput.MultilineOptions.create(
                        settings.jailingReasonInputMaxLines(), settings.jailingReasonInputMaxHeight()));
        return Arrays.asList(reasonBox, timeInput(style));
    }

    /**
     * The reason the box starts filled with. Plain text, not MiniMessage: a text box holds
     * characters, so tags would show as typed and be stored as the reason.
     */
    private @NotNull String autoReason() {
        String template = text.settings().autoReason();
        if (template == null || template.isBlank()) {
            return "";
        }
        String resolved = template;
        for (Map.Entry<String, String> placeholder : placeholders.entrySet()) {
            resolved = resolved.replace(placeholder.getKey(), placeholder.getValue());
        }
        return resolved;
    }

    /** The jail time box, which a fugitive's form does not have. */
    private @Nullable DialogInput timeInput(@NotNull DialogStyle style) {
        if (recaptureSentence != null) {
            return null;
        }
        String initial = typed == null ? JailTimeBox.prefill(chargedMinutes) : typed.time();
        return MenuDialogs.textBox(style, TIME_KEY, text.text(text.settings().timeInputLabel()), initial,
                TIME_MAX_LENGTH);
    }

    @Override
    protected @NotNull CompletableFuture<@Nullable Outcome> act(
            @NotNull Player officer, @NotNull DialogResponseView response) {
        JailConfirmMenuSettings settings = text.settings();
        String reason = MenuDialogs.typed(response, REASON_KEY);
        String time = MenuDialogs.typed(response, TIME_KEY);
        typed = new Typed(reason, time);

        // A fugitive's form has no time box, so the length stays zero and the recapture works it out.
        long sentenceMs = 0L;
        if (recaptureSentence == null) {
            if (!(TypedAmounts.duration(time) instanceof Parsed.Ok<Duration>(Duration length))) {
                return refused(settings.timeRefusedText());
            }
            sentenceMs = length.toMillis();
        }

        if (!targetPlayer.isOnline()) {
            return refused(settings.targetOfflineText());
        }

        JailResult result = plugin.getJailingManager().jailPlayer(
                new JailingEntryImp(officer, targetPlayer, targetJail), reason, sentenceMs);
        if (!result.success()) {
            // The jailing says why in chat (already jailed, a jail with no teleport or solitary, no
            // sentence), and none of those changes by trying again. So the screen closes, as it did
            // before dialogs, and the reason can be read under this line.
            officer.sendMessage(text.text(settings.jailFailedText()));
            officer.closeDialog();
            return CompletableFuture.completedFuture(null);
        }
        plugin.getJailProcessingManager().stopProcessing(targetPlayer);
        // The suspect is now in the world, in jail: nothing is left for this trail to show.
        officer.closeDialog();
        return CompletableFuture.completedFuture(null);
    }

    /** Shows the form again with what was typed, and a red line at the top. */
    private @NotNull CompletableFuture<@Nullable Outcome> refused(@NotNull String template) {
        return CompletableFuture.completedFuture(Outcome.refused(StatusLine.error(text.text(template))));
    }
}
