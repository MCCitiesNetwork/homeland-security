package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailResult;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.Parsed;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.TypedAmounts;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.RecaptureSentence;
import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;

/**
 * The jailing form: names the suspect and the jail, and asks for the reason and the jail time.
 * <p>
 * The reason starts filled in from the charges. The time starts at what the outstanding charges add
 * up to. A fugitive goes back to the sentence they escaped, which the plugin works out, so their form
 * has no time box.
 */
public class JailConfirmMenu extends ConfirmScreen {

    private static final @NotNull String REASON_KEY = "jailing_reason";
    private static final @NotNull String TIME_KEY = "jail_time";

    /** Most characters the jail time box accepts. */
    private static final int TIME_MAX_LENGTH = 32;

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull JailHost jailHost;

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

    /** The minutes the target's outstanding charges added up to when the form was built; empty when their record could not be read. */
    private final @NotNull OptionalLong chargedMinutes;

    private final @NotNull List<String> outstandingReasons;

    /**
     * What the target goes back to serving when they are a fugitive; null when they are not.
     */
    private @Nullable RecaptureSentence recaptureSentence;

    private final @NotNull Map<String, String> placeholders;
    private final @NotNull ScreenText<JailConfirmMenuSettings> text;

    /**
     * What the boxes hold. A refusal shows the form again through {@link #reopen()}, so what was
     * typed on the click is kept here first. Null shows the pre-filled text.
     */
    private @Nullable Typed typed;

    private JailConfirmMenu(
            @NotNull JailHost plugin,
            @NotNull Player targetPlayer,
            @NotNull Region targetJail,
            int wantedLevel,
            @NotNull OptionalLong chargedMinutes,
            @NotNull List<String> outstandingReasons
    ) {
        super(plugin);
        this.jailHost = plugin;
        this.targetPlayer = targetPlayer;
        this.targetJail = targetJail;
        this.wantedLevel = wantedLevel;
        this.chargedMinutes = chargedMinutes.isPresent() ? OptionalLong.of(Math.max(0L, chargedMinutes.getAsLong())) : chargedMinutes;
        this.outstandingReasons = List.copyOf(outstandingReasons);
        JailConfirmMenuSettings settings = plugin.jailMenuConfigProvider().jailConfirmMenuConfig();
        this.placeholders = Map.of(
                "%player_name%", targetPlayer.getName(),
                "%jail_name%", targetJail.identifier(),
                "%wanted_level%", String.valueOf(wantedLevel),
                "%wanted_reasons%", settings.formatWantedReasons(outstandingReasons));
        this.text = new ScreenText<>(settings, placeholders);
    }

    /**
     * The form as it first opens.
     *
     * @param chargedMinutes     the minutes the target's outstanding charges add up to, or empty when
     *                           their record could not be read: the box then opens empty, and the
     *                           jail time is held to {@code max-jail-time-hours}
     * @param outstandingReasons the reasons they still answer for, oldest first
     */
    static @NotNull JailConfirmMenu of(
            @NotNull JailHost plugin,
            @NotNull Player targetPlayer,
            @NotNull Region targetJail,
            int wantedLevel,
            @NotNull OptionalLong chargedMinutes,
            @NotNull List<String> outstandingReasons
    ) {
        return new JailConfirmMenu(plugin, targetPlayer, targetJail, wantedLevel, chargedMinutes,
                outstandingReasons);
    }

    /** {@link #of(JailHost, Player, Region, int, OptionalLong, List)} for a fugitive, with what they go back to serving. */
    static @NotNull JailConfirmMenu of(
            @NotNull JailHost plugin,
            @NotNull Player targetPlayer,
            @NotNull Region targetJail,
            int wantedLevel,
            @NotNull OptionalLong chargedMinutes,
            @NotNull List<String> outstandingReasons,
            @NotNull RecaptureSentence recaptureSentence
    ) {
        JailConfirmMenu menu = of(plugin, targetPlayer, targetJail, wantedLevel, chargedMinutes, outstandingReasons);
        menu.recaptureSentence = recaptureSentence;
        return menu;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        JailConfirmMenu menu = of(jailHost, targetPlayer, targetJail, wantedLevel, chargedMinutes, outstandingReasons);
        menu.recaptureSentence = recaptureSentence;
        menu.typed = typed;
        return menu;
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
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        return List.of(
                MenuDialogs.text(style, text.text(text.settings().summaryText())),
                fugitiveReturn().map(line -> MenuDialogs.text(style, line)).orElseGet(MenuDialogs::noLine));
    }

    /** A fugitive's sentence, worked out, in place of the jail time box. Blank shows nothing. */
    private @NotNull Optional<Component> fugitiveReturn() {
        String template = text.settings().fugitiveReturnMiniMessage();
        if (recaptureSentence == null || template == null || template.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(text.text(template, Map.of(
                "%owed%", DurationUtil.format(recaptureSentence.owedMs()),
                "%at_large%", DurationUtil.format(recaptureSentence.atLargeMs()),
                "%total%", DurationUtil.format(recaptureSentence.totalMs()))));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.ACTION;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        return text.text(text.settings().sendButtonLabel());
    }

    /**
     * Drawn for nobody in particular, as tests and the wiring check draw it, the time box's label names
     * no limit. An officer is always shown {@link #inputs(DialogStyle, Player)}.
     */
    @Override
    protected @NotNull List<? extends DialogInput> inputs(@NotNull DialogStyle style) {
        return List.of(reasonInput(style), timeInput(style, JailTimeLimit.NONE));
    }

    /** Drawn for an officer, the time box's label names the longest they may send. */
    @Override
    protected @NotNull List<? extends DialogInput> inputs(@NotNull DialogStyle style, @NotNull Player viewer) {
        return List.of(reasonInput(style), timeInput(style, limitFor(viewer)));
    }

    private @NotNull DialogInput reasonInput(@NotNull DialogStyle style) {
        JailConfirmMenuSettings settings = text.settings();
        String reason = typed == null ? autoReason() : typed.reason();
        return MenuDialogs.textBox(style, REASON_KEY, text.text(settings.reasonInputLabel()),
                reason, settings.jailingReasonInputMaxLength(),
                TextDialogInput.MultilineOptions.create(
                        settings.jailingReasonInputMaxLines(), settings.jailingReasonInputMaxHeight()));
    }

    /**
     * The longest jail time {@code officer} may send: {@code max-jail-time-hours}, but never less than
     * the charges the jailing settles, since the box starts at that total and a form never refuses
     * what it put in the box. The total is worked out again each time, so charges filed while the
     * form sat open count. With no record read it is {@code max-jail-time-hours} alone. Read each time, so
     * {@code /hs reload} lands.
     */
    private @NotNull JailTimeLimit limitFor(@NotNull Player officer) {
        return JailTimeLimit.forJailing(jailHost.jailingConfig(), officer::hasPermission,
                chargedMinutes, chargedNow());
    }

    /** The minutes the target's outstanding charges add up to now, when their record is held. */
    private @NotNull OptionalLong chargedNow() {
        return jailHost.playerRecordManager().getCachedCriminalRecord(targetPlayer.getUniqueId())
                .map(record -> OptionalLong.of(
                        OutstandingSentence.minutes(record, jailHost.jailMenuConfigProvider())))
                .orElseGet(OptionalLong::empty);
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

    /** The jail time box, which a fugitive's form does not have. Its label names {@code limit}, when there is one. */
    private @NotNull DialogInput timeInput(@NotNull DialogStyle style, @NotNull JailTimeLimit limit) {
        if (recaptureSentence != null) {
            return MenuDialogs.noInput();
        }
        String initial = typed == null ? JailTimeBox.prefill(chargedMinutes.orElse(0L)) : typed.time();
        Component label = limit.isCapped()
                ? text.text(text.settings().timeInputCappedLabel(), limit.placeholders())
                : text.text(text.settings().timeInputLabel());
        return MenuDialogs.textBox(style, TIME_KEY, label, initial, TIME_MAX_LENGTH);
    }

    @Override
    protected @NotNull CompletableFuture<Outcome> act(
            @NotNull Player officer, @NotNull DialogResponseView response) {
        JailConfirmMenuSettings settings = text.settings();
        String reason = MenuDialogs.typed(response, REASON_KEY, settings.jailingReasonInputMaxLength());
        String time = MenuDialogs.typed(response, TIME_KEY, TypedAmounts.readLength(TIME_MAX_LENGTH));
        typed = new Typed(reason, time);

        // A fugitive's form has no time box, so the length stays zero and the recapture works it out.
        long sentenceMs = 0L;
        if (recaptureSentence == null) {
            JailTimeLimit limit = limitFor(officer);
            if (!(limit.longest().read(time) instanceof Parsed.Ok<Duration>(Duration length))) {
                return refused(settings.timeRefusedResult(), limit.tags());
            }
            sentenceMs = length.toMillis();
        }

        // A suspect who disconnected is jailed all the same, in absentia: the jail pauses the sentence
        // and their next login takes them there. One who has logged back in since the form opened is
        // jailed as they are now, so they are taken there at once.
        Player target = Optional.ofNullable(jailHost.plugin().getServer().getPlayer(targetPlayer.getUniqueId()))
                .orElse(targetPlayer);
        // One hidden since the form opened is offline to this officer, but would be moved all the same.
        if (target.isOnline() && !Visibility.of(jailHost.plugin().getServer()).canSee(officer, target)) {
            return refused(settings.jailFailedText());
        }

        JailResult result = jailHost.jailingManager().jailPlayer(
                new JailingEntryImp(officer, target, targetJail), reason, sentenceMs);
        switch (result) {
            case JailResult.Refused refusal -> {
                // Refused before anybody moved: already jailed, a jail with no teleport or solitary, no
                // sentence. The jail says why in chat, behind the dialog, so the form says it too, shown
                // again with what was typed.
                return CompletableFuture.completedFuture(Outcome.refused(StatusLine.error(JailRefusals.line(
                        refusal, targetJail, targetPlayer.getName(), jailHost.jailNotificationConfig(),
                        text.text(settings.jailFailedText())))));
            }
            case JailResult.Jailed _ -> {
            }
        }
        jailHost.jailProcessingManager().stopProcessing(target);
        if (!target.isOnline()) {
            // Nobody was moved, so the officer stays on the trail and is told the sentence waits for them.
            return Outcome.done(StatusLine.ok(text.text(settings.sentencedInAbsentiaResult()))).now();
        }
        // The suspect is now in the world, in jail: nothing is left for this trail to show.
        officer.closeDialog();
        return Outcome.inWorld().now();
    }

    /** Shows the form again with what was typed, and a red line at the top. */
    private @NotNull CompletableFuture<Outcome> refused(@NotNull String template) {
        return refused(template, Map.of());
    }

    /** {@link #refused(String)}, with {@code tags} bound in the line. */
    private @NotNull CompletableFuture<Outcome> refused(@NotNull String template, @NotNull Map<String, Component> tags) {
        return CompletableFuture.completedFuture(Outcome.refused(StatusLine.error(text.text(template, Map.of(), tags))));
    }
}
