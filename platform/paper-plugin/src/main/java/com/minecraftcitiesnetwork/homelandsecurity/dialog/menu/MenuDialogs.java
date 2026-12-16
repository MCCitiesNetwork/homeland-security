package com.minecraftcitiesnetwork.homelandsecurity.dialog.menu;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Builds a menu's dialog straight from Paper's dialog API, the way Realty's dialogs are built.
 *
 * <p>A button carries its own click handler, so a button cannot point at a handler that does not
 * exist. Pass {@link MenuButton#none()}, {@link #noLine()} or {@link #noInput()} for anything that does
 * not apply to this player: it is left out.</p>
 *
 * <p>A dialog's buttons share one {@link ClickHandlers}: the first click runs its handler and lets go
 * of every handler in the dialog, since the dialog closes after it.</p>
 *
 * <p>Every method takes the {@link DialogStyle} as a value. A screen reads the style once at the start
 * of its {@code render} and passes it to each call.</p>
 */
public final class MenuDialogs {

    /**
     * How long a button's click callback stays registered. Adventure's default is twelve hours, and
     * a dialog closed with escape is never clicked, so nothing else lets go of its handlers. An hour
     * bounds that; a dialog left open longer than this has dead buttons and has to be opened again.
     */
    private static final @NotNull Duration CLICK_LIFETIME = Duration.ofHours(1);

    private static final @NotNull ClickCallback.Options CLICK_OPTIONS = ClickCallback.Options.builder()
            .uses(1)
            .lifetime(CLICK_LIFETIME)
            .build();

    /** The section sign, which the client reads as the start of a colour or style code. */
    private static final char COLOUR_CODE = '\u00a7';

    private MenuDialogs() {
    }

    /**
     * A screen with its buttons in one column and {@code exit} in the exit slot. Escape runs the
     * exit button's handler. With no buttons it is a notice whose one button is {@code exit}.
     * <p>
     * Every button but the exit is gated by {@code menu}'s {@link NavigableMenu#permitted}: a click
     * from a player who may no longer use the screen closes the dialog and runs nothing. A
     * {@link MenuButton#none()}, a {@link #noLine()} and a {@link #noInput()} are left out, here and
     * nowhere else.
     *
     * @param menu   the screen this dialog shows; pass {@code this}
     * @param status the result of the last action, shown first in the body; {@link StatusLine#none()} for none
     * @param exit   a button that is drawn: never {@link MenuButton#none()}
     */
    public static @NotNull Dialog screen(@NotNull NavigableMenu menu,
                                         @NotNull DialogStyle style,
                                         @NotNull Component title,
                                         @NotNull StatusLine status,
                                         @NotNull List<? extends DialogBody> body,
                                         @NotNull List<? extends DialogInput> inputs,
                                         @NotNull List<? extends MenuButton> buttons,
                                         @NotNull MenuButton exit) {
        Objects.requireNonNull(exit, "exit");
        if (!(exit instanceof LiveButton liveExit)) {
            throw new IllegalArgumentException("a screen's exit is a button that is drawn, never MenuButton.none()");
        }
        DialogBase builtBase = base(title, true, fullBody(status, style, present(body, noLine())), inputs);
        ClickHandlers handlers = new ClickHandlers(style.logger());
        List<ActionButton> builtButtons = new ArrayList<>(buttons.size());
        for (LiveButton button : live(buttons)) {
            builtButtons.add(bind(gated(menu, button), handlers));
        }
        ActionButton builtExit = bind(liveExit, handlers);
        DialogType type = builtButtons.isEmpty()
                ? DialogType.notice(builtExit)
                : DialogType.multiAction(builtButtons).columns(1).exitAction(builtExit).build();
        return Dialog.create(factory -> factory.empty().base(builtBase).type(type));
    }

    /**
     * A screen with no way off it: no exit button, and Escape does nothing. Its one button is the
     * client's own notice button, which has no action and only hides the window. For the loading
     * screen an action waits on, which goes when the action's result lands.
     *
     * @param body the one line of its body, or {@link #noLine()} for none
     */
    public static @NotNull Dialog waiting(@NotNull Component title, @NotNull DialogBody body) {
        DialogBase builtBase = base(title, false, present(List.of(body), noLine()), List.of());
        return Dialog.create(factory -> factory.empty().base(builtBase).type(DialogType.notice()));
    }

    /** A line of body text at the style's body width. */
    public static @NotNull DialogBody text(@NotNull DialogStyle style, @NotNull Component text) {
        return DialogBody.plainMessage(text, style.bodyWidth());
    }

    /**
     * No line: a line of a screen's body that does not apply, which {@link #screen} and {@link #waiting}
     * leave out. It is never shown: nothing but this class makes a dialog, and both leave it out.
     */
    public static @NotNull DialogBody noLine() {
        return LeftOut.LINE;
    }

    /**
     * No input: an input that does not apply, which {@link #screen} leaves out. It is never shown:
     * nothing but this class makes a dialog.
     */
    public static @NotNull DialogInput noInput() {
        return LeftOut.INPUT;
    }

    /**
     * A one-line text box at the style's body width, which the dialog asks to be sent. {@code initial}
     * is cut to {@code maxLength}: Paper refuses a dialog whose box starts longer than it may hold, so a
     * long pre-filled reason or a typed value kept from a refusal would otherwise break the screen.
     *
     * @param key       the box's key, which {@link #typed} reads it back by
     * @param initial   what the box starts holding
     * @param maxLength the most characters the box holds, and never more than {@link #LONGEST_TYPED}, so
     *                  a box and the read of it agree whatever a file asks for
     */
    public static @NotNull DialogInput textBox(@NotNull DialogStyle style, @NotNull String key,
                                               @NotNull Component label, @NotNull String initial, int maxLength) {
        int length = Math.min(maxLength, LONGEST_TYPED);
        return DialogInput.text(key, style.bodyWidth(), label, true, fit(initial, length), length, null);
    }

    /**
     * {@link #textBox(DialogStyle, String, Component, String, int)}, several lines high as
     * {@code multiline} says.
     */
    public static @NotNull DialogInput textBox(@NotNull DialogStyle style, @NotNull String key,
                                               @NotNull Component label, @NotNull String initial, int maxLength,
                                               @NotNull TextDialogInput.MultilineOptions multiline) {
        int length = Math.min(maxLength, LONGEST_TYPED);
        return DialogInput.text(key, style.bodyWidth(), label, true, fit(initial, length), length, multiline);
    }

    /**
     * The most characters a box holds and {@link #typed} reads, whatever a file asks for: a box made
     * with a longer length is made with this one. Longer than any shipped box, short enough that
     * nothing typed can fill a chat line or a row.
     */
    static final int LONGEST_TYPED = 2_048;

    /**
     * {@code initial}, cut to {@code maxLength} characters. A cut never lands inside a surrogate pair, so
     * a character outside the basic plane is kept whole or left out whole.
     */
    static @NotNull String fit(@NotNull String initial, int maxLength) {
        if (initial.length() <= maxLength) {
            return initial;
        }
        int end = maxLength;
        if (end > 0 && Character.isHighSurrogate(initial.charAt(end - 1))) {
            end--;
        }
        return initial.substring(0, end);
    }

    /**
     * What the player typed in the text box {@code key}, trimmed; empty when the box was empty or
     * absent.
     * <p>
     * A box's length and the characters it takes are the client's to enforce, and a modified client
     * enforces neither: on a live server a reason of five thousand characters was stored whole. So
     * what comes back is held to what the box allowed. It is cut to {@code maxLength}, the length the
     * screen made the box with, and the character that starts a colour code and every control
     * character are dropped, since the client would draw the first as formatting on every screen that
     * shows the text, and so is every format character, which can reverse the line it is in. The text
     * is stripped before it is cut, so spaces round it do not use up the box's length. A line break is kept, as a multi-line box
     * needs it; a carriage return is dropped.
     *
     * @param maxLength the length the box was made with; no box is read past {@link #LONGEST_TYPED}
     */
    public static @NotNull String typed(@NotNull DialogResponseView response, @NotNull String key, int maxLength) {
        String typed = response.getText(key);
        if (typed == null) {
            return "";
        }
        int cap = Math.min(maxLength, LONGEST_TYPED);
        String stripped = typed.strip();
        StringBuilder kept = new StringBuilder(Math.min(stripped.length(), cap));
        for (int at = 0; at < stripped.length(); ) {
            int character = stripped.codePointAt(at);
            at += Character.charCount(character);
            if (isDropped(character)) {
                continue;
            }
            if (kept.length() + Character.charCount(character) > cap) {
                break;
            }
            kept.appendCodePoint(character);
        }
        return kept.toString().strip();
    }

    /**
     * Whether {@code character} is left out of what was typed: the colour-code character, a control
     * character other than a line break, and a format character, such as the right-to-left override,
     * that reorders or hides the text around it. The zero-width joiner stays: it only joins emoji into
     * one, as a family or a flag, and moves nothing.
     */
    private static boolean isDropped(int character) {
        return character == COLOUR_CODE
                || (Character.isISOControl(character) && character != '\n')
                || (Character.getType(character) == Character.FORMAT && character != ZERO_WIDTH_JOINER);
    }

    /** Joins emoji into one; the one format character a typed value keeps. */
    private static final int ZERO_WIDTH_JOINER = 0x200D;

    /**
     * The option the player chose in the list {@code key}, when it is one of {@code offered}; empty when
     * the box was absent or holds anything else, which only a modified client can send.
     */
    public static @NotNull Optional<String> chosen(@NotNull DialogResponseView response, @NotNull String key,
                                                   @NotNull Collection<String> offered) {
        return Optional.ofNullable(response.getText(key)).filter(offered::contains);
    }

    /**
     * The value the player chose in the list {@code key}: the one of {@code offered} whose option id,
     * by {@code idOf}, is what was sent. Empty as {@link #chosen(DialogResponseView, String, Collection)} is.
     */
    public static <T> @NotNull Optional<T> chosen(@NotNull DialogResponseView response, @NotNull String key,
                                                  @NotNull Collection<T> offered, @NotNull Function<? super T, String> idOf) {
        String sent = response.getText(key);
        return offered.stream().filter(value -> idOf.apply(value).equals(sent)).findFirst();
    }

    /**
     * A button for {@code role}, at the style's button width, with its label coloured by the role and
     * {@code tooltip} shown on hover. A button that does not apply is {@link MenuButton#none()}.
     */
    public static @NotNull MenuButton button(@NotNull DialogStyle style,
                                             @NotNull ButtonRole role,
                                             @NotNull Component label,
                                             @NotNull Component tooltip,
                                             @NotNull ClickHandler handler) {
        Objects.requireNonNull(handler, "handler");
        LiveButton button = live(style, role, label, handler);
        button.builder().tooltip(tooltip);
        return button;
    }

    /** {@link #button(DialogStyle, ButtonRole, Component, Component, ClickHandler)}, with no tooltip. */
    public static @NotNull MenuButton button(@NotNull DialogStyle style,
                                             @NotNull ButtonRole role,
                                             @NotNull Component label,
                                             @NotNull ClickHandler handler) {
        Objects.requireNonNull(handler, "handler");
        return live(style, role, label, handler);
    }

    /**
     * {@link #button(DialogStyle, ButtonRole, Component, Component, ClickHandler)}, for a button that
     * needs a node the rest of its screen does not, such as one action on a screen others may also use.
     * It is {@link MenuButton#none()} when {@code viewer} fails {@code may}, and a click from a player who
     * fails it by then closes the dialog, the answer the screen's own gate gives. A button that opens a
     * screen needs no click check, since the navigator refuses a screen the player may not see.
     *
     * @param viewer who the screen is built for
     * @param may    who may use the button, such as {@code HomelandSecurityPermission.VOID::has}
     */
    public static @NotNull MenuButton button(@NotNull DialogStyle style,
                                             @NotNull ButtonRole role,
                                             @NotNull Component label,
                                             @NotNull Component tooltip,
                                             @NotNull Player viewer,
                                             @NotNull Predicate<? super Player> may,
                                             @NotNull ClickHandler handler) {
        Objects.requireNonNull(handler, "handler");
        return may.test(viewer) ? button(style, role, label, tooltip, whilePermitted(may, handler)) : MenuButton.none();
    }

    /**
     * {@link #button(DialogStyle, ButtonRole, Component, Component, Player, Predicate, ClickHandler)},
     * with no tooltip.
     */
    public static @NotNull MenuButton button(@NotNull DialogStyle style,
                                             @NotNull ButtonRole role,
                                             @NotNull Component label,
                                             @NotNull Player viewer,
                                             @NotNull Predicate<? super Player> may,
                                             @NotNull ClickHandler handler) {
        Objects.requireNonNull(handler, "handler");
        return may.test(viewer) ? button(style, role, label, whilePermitted(may, handler)) : MenuButton.none();
    }

    /** The exit button: Back, Cancel or Close. Escape runs its handler as well. */
    public static @NotNull MenuButton exit(@NotNull DialogStyle style,
                                           @NotNull Component label,
                                           @NotNull ClickHandler handler) {
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(handler, "handler");
        return live(style, ButtonRole.EXIT, label, handler);
    }

    /**
     * The exit of a screen on the trail: Back, named after the screen under it, which goes back to
     * it. On a screen with nothing under it, it is Close. Both labels come from the style.
     */
    public static @NotNull MenuButton backExit(@NotNull DialogStyle style, @NotNull Player viewer) {
        return exit(style, MenuNavigator.backLabel(viewer, style.closeLabel(), style.backLabelPrefix()),
                (player, _) -> MenuNavigator.back(player));
    }

    /**
     * The exit of a screen that can be opened with nothing under it, such as by a command, and that
     * still has a screen it belongs under. With a screen under it, it is the plain Back. With none,
     * it is Back named after {@code parent}, which opens {@code parent} as the start of a new trail.
     */
    public static @NotNull MenuButton backExit(@NotNull DialogStyle style, @NotNull Player viewer,
                                               @NotNull Supplier<? extends NavigableMenu> parent) {
        if (MenuNavigator.hasPrevious(viewer)) {
            return backExit(style, viewer);
        }
        return exit(style, style.backLabelPrefix().append(parent.get().subject()),
                (player, _) -> MenuNavigator.back(player, parent));
    }

    /** The exit of a confirmation: the style's Cancel, which goes back to the screen under it. */
    public static @NotNull MenuButton cancelExit(@NotNull DialogStyle style) {
        return cancelExit(style, style.cancelLabel());
    }

    /**
     * The exit of a confirmation under its own label, which goes back to the screen under it. Only
     * for a confirmation whose Cancel truly reads otherwise, such as Surrender's "Not yet".
     */
    public static @NotNull MenuButton cancelExit(@NotNull DialogStyle style, @NotNull Component label) {
        return exit(style, label, (player, _) -> MenuNavigator.back(player));
    }

    // ------------------------------------------------------------------ machinery

    /** A drawn button for {@code role} at the style's width, with its label coloured by the role. */
    private static @NotNull LiveButton live(@NotNull DialogStyle style, @NotNull ButtonRole role,
                                            @NotNull Component label, @NotNull ClickHandler handler) {
        ActionButton.Builder builder = ActionButton.builder(role.render(label, style))
                .width(style.buttonWidth());
        return new LiveButton(builder, handler);
    }

    /** {@code button}, its click run only while {@code menu} is {@link NavigableMenu#permitted}. */
    private static @NotNull LiveButton gated(@NotNull NavigableMenu menu, @NotNull LiveButton button) {
        return new LiveButton(button.builder(), whilePermitted(menu::permitted, button.handler()));
    }

    /** {@code click}, run only for a player {@code may} accepts; otherwise the dialog closes. */
    static @NotNull ClickHandler whilePermitted(@NotNull Predicate<? super Player> may, @NotNull ClickHandler click) {
        return (player, response) -> {
            if (!may.test(player)) {
                player.closeDialog();
                return;
            }
            click.click(player, response);
        };
    }

    /**
     * Builds {@code button} for a dialog whose clicks go through {@code handlers}. The first click on
     * any button of the dialog runs its handler and releases them all.
     */
    private static @NotNull ActionButton bind(@NotNull LiveButton button, @NotNull ClickHandlers handlers) {
        DialogAction action = DialogAction.customClick(handlers.callbackFor(button.handler()), CLICK_OPTIONS);
        return button.builder().action(action).build();
    }

    private static @NotNull DialogBase base(@NotNull Component title,
                                            boolean canCloseWithEscape,
                                            @NotNull List<DialogBody> body,
                                            @NotNull List<? extends DialogInput> inputs) {
        DialogBase.Builder base = DialogBase.builder(title)
                .canCloseWithEscape(canCloseWithEscape)
                .pause(true)
                .afterAction(DialogBase.DialogAfterAction.CLOSE);
        if (!body.isEmpty()) {
            base.body(body);
        }
        List<DialogInput> builtInputs = present(inputs, noInput());
        if (!builtInputs.isEmpty()) {
            base.inputs(builtInputs);
        }
        return base.build();
    }

    /** {@code status} first, unless it is none, then {@code shown}, the lines of the body that are shown. */
    static @NotNull List<DialogBody> fullBody(@NotNull StatusLine status, @NotNull DialogStyle style,
                                              @NotNull List<DialogBody> shown) {
        List<DialogBody> full = new ArrayList<>(shown.size() + 1);
        if (!status.isNone()) {
            full.add(status.body(style));
        }
        full.addAll(shown);
        return full;
    }

    /** The buttons of {@code buttons} that are drawn: every one but a none. */
    static @NotNull List<LiveButton> live(@NotNull List<? extends MenuButton> buttons) {
        List<LiveButton> live = new ArrayList<>(buttons.size());
        for (MenuButton button : buttons) {
            if (button instanceof LiveButton drawn) {
                live.add(drawn);
            }
        }
        return live;
    }

    /**
     * The lines or inputs of {@code items} that are shown: every one but {@code none}, the stand-in for
     * one that is left out.
     */
    static <T> @NotNull List<T> present(@NotNull List<? extends T> items, @NotNull T none) {
        List<T> present = new ArrayList<>(items.size());
        for (T item : items) {
            if (item != none) {
                present.add(item);
            }
        }
        return present;
    }

    /**
     * The stand-ins {@link #noLine()} and {@link #noInput()} hand out, compared by identity and left out
     * before a dialog is made. Paper makes them, so they are made the first time one is asked for, on a
     * running server.
     */
    private static final class LeftOut {

        private static final @NotNull DialogBody LINE = DialogBody.plainMessage(Component.empty());
        private static final @NotNull DialogInput INPUT = DialogInput.bool("left_out", Component.empty()).build();

        private LeftOut() {
        }
    }
}
