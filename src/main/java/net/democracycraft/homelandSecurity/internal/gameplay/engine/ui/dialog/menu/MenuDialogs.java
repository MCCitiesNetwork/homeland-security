package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Builds a menu's dialog straight from Paper's dialog API, the way Realty's dialogs are built.
 *
 * <p>A button carries its own click handler, so a button cannot point at a handler that does not
 * exist. Pass {@code null} for anything that does not apply to this player: it is left out.</p>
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
    private static final Duration CLICK_LIFETIME = Duration.ofHours(1);

    private static final ClickCallback.Options CLICK_OPTIONS = ClickCallback.Options.builder()
            .uses(1)
            .lifetime(CLICK_LIFETIME)
            .build();

    private MenuDialogs() {
    }

    /**
     * A screen with its buttons in one column and {@code exit} in the exit slot. Escape runs the
     * exit button's handler. With no buttons it is a notice whose one button is {@code exit}.
     * <p>
     * Every button but the exit is gated by {@code menu}'s {@link NavigableMenu#permitted}: a click
     * from a player who may no longer use the screen closes the dialog and runs nothing.
     *
     * @param menu   the screen this dialog shows; pass {@code this}
     * @param status the result of the last action, shown first in the body; {@code null} for none
     */
    public static @NotNull Dialog screen(@NotNull NavigableMenu menu,
                                         @NotNull DialogStyle style,
                                         @NotNull Component title,
                                         @Nullable StatusLine status,
                                         @NotNull List<? extends @Nullable DialogBody> body,
                                         @NotNull List<? extends @Nullable DialogInput> inputs,
                                         @NotNull List<? extends @Nullable MenuButton> buttons,
                                         @NotNull MenuButton exit) {
        Objects.requireNonNull(exit, "exit");
        List<DialogBody> fullBody = new ArrayList<>(body.size() + 1);
        if (status != null) {
            fullBody.add(status.body(style));
        }
        fullBody.addAll(present(body));
        DialogBase builtBase = base(title, true, fullBody, inputs);
        ClickHandlers handlers = new ClickHandlers();
        List<ActionButton> builtButtons = new ArrayList<>(buttons.size());
        for (MenuButton button : present(buttons)) {
            builtButtons.add(bind(gated(menu, button), handlers));
        }
        ActionButton builtExit = bind(exit, handlers);
        DialogType type = builtButtons.isEmpty()
                ? DialogType.notice(builtExit)
                : DialogType.multiAction(builtButtons).columns(1).exitAction(builtExit).build();
        return Dialog.create(factory -> factory.empty().base(builtBase).type(type));
    }

    /**
     * A screen with no way off it: no exit button, and Escape does nothing. Its one button is the
     * client's own notice button, which has no action and only hides the window. For the loading
     * screen an action waits on, which goes when the action's result lands.
     */
    public static @NotNull Dialog waiting(@NotNull Component title, @Nullable DialogBody body) {
        DialogBase builtBase = base(title, false, body == null ? List.of() : List.of(body), List.of());
        return Dialog.create(factory -> factory.empty().base(builtBase).type(DialogType.notice()));
    }

    /**
     * A line of body text at the style's body width. A {@code null} text gives a {@code null} line,
     * which {@link #screen} leaves out.
     */
    public static @Nullable DialogBody text(@NotNull DialogStyle style, @Nullable Component text) {
        return text == null ? null : DialogBody.plainMessage(text, style.bodyWidth());
    }

    /**
     * A one-line text box at the style's body width, which the dialog asks to be sent. {@code initial}
     * is cut to {@code maxLength}: Paper refuses a dialog whose box starts longer than it may hold, so a
     * long pre-filled reason or a typed value kept from a refusal would otherwise break the screen.
     *
     * @param key       the box's key, which {@link #typed} reads it back by
     * @param initial   what the box starts holding
     * @param maxLength the most characters the box holds
     */
    public static @NotNull DialogInput textBox(@NotNull DialogStyle style, @NotNull String key,
                                               @NotNull Component label, @NotNull String initial, int maxLength) {
        return textBox(style, key, label, initial, maxLength, null);
    }

    /**
     * {@link #textBox(DialogStyle, String, Component, String, int)}, several lines high when
     * {@code multiline} is given.
     */
    public static @NotNull DialogInput textBox(@NotNull DialogStyle style, @NotNull String key,
                                               @NotNull Component label, @NotNull String initial, int maxLength,
                                               @Nullable TextDialogInput.MultilineOptions multiline) {
        return DialogInput.text(key, style.bodyWidth(), label, true, fit(initial, maxLength), maxLength, multiline);
    }

    /** {@code initial}, cut to {@code maxLength} characters. */
    static @NotNull String fit(@NotNull String initial, int maxLength) {
        return initial.length() > maxLength ? initial.substring(0, maxLength) : initial;
    }

    /** What the player typed in the text box {@code key}, trimmed; empty when the box was empty or absent. */
    public static @NotNull String typed(@NotNull DialogResponseView response, @NotNull String key) {
        String typed = response.getText(key);
        return typed == null ? "" : typed.strip();
    }

    /**
     * A button for {@code role}, at the style's button width, with its label coloured by the role.
     * A {@code null} label gives a {@code null} button, which {@link #screen} leaves out.
     */
    public static @Nullable MenuButton button(@NotNull DialogStyle style,
                                              @NotNull ButtonRole role,
                                              @Nullable Component label,
                                              @Nullable Component tooltip,
                                              @NotNull ClickHandler handler) {
        Objects.requireNonNull(handler, "handler");
        if (label == null) {
            return null;
        }
        ActionButton.Builder builder = ActionButton.builder(role.render(label, style))
                .width(style.buttonWidth());
        if (tooltip != null) {
            builder.tooltip(tooltip);
        }
        return new MenuButton(builder, handler);
    }

    /**
     * {@link #button(DialogStyle, ButtonRole, Component, Component, ClickHandler)}, for a button that
     * needs a node the rest of its screen does not, such as one action on a screen others may also use.
     * It is left out when {@code viewer} fails {@code may}, and a click from a player who fails it by
     * then closes the dialog, the answer the screen's own gate gives. A button that opens a screen
     * needs no click check, since the navigator refuses a screen the player may not see.
     *
     * @param viewer who the screen is built for
     * @param may    who may use the button, such as {@code HomelandSecurityPermission.VOID::has}
     */
    public static @Nullable MenuButton button(@NotNull DialogStyle style,
                                              @NotNull ButtonRole role,
                                              @Nullable Component label,
                                              @Nullable Component tooltip,
                                              @NotNull Player viewer,
                                              @NotNull Predicate<? super Player> may,
                                              @NotNull ClickHandler handler) {
        Objects.requireNonNull(handler, "handler");
        return may.test(viewer) ? button(style, role, label, tooltip, whilePermitted(may, handler)) : null;
    }

    /** The exit button: Back, Cancel or Close. Escape runs its handler as well. */
    public static @NotNull MenuButton exit(@NotNull DialogStyle style,
                                           @NotNull Component label,
                                           @NotNull ClickHandler handler) {
        Objects.requireNonNull(label, "label");
        return Objects.requireNonNull(button(style, ButtonRole.EXIT, label, null, handler));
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

    /** {@code button}, its click run only while {@code menu} is {@link NavigableMenu#permitted}. */
    private static @NotNull MenuButton gated(@NotNull NavigableMenu menu, @NotNull MenuButton button) {
        ClickHandler handler = button.handler();
        return handler == null ? button : new MenuButton(button.builder(), whilePermitted(menu::permitted, handler));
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
    private static @NotNull ActionButton bind(@NotNull MenuButton button, @NotNull ClickHandlers handlers) {
        DialogAction action = DialogAction.customClick(handlers.callbackFor(button.handler()), CLICK_OPTIONS);
        return button.builder().action(action).build();
    }

    private static @NotNull DialogBase base(@NotNull Component title,
                                            boolean canCloseWithEscape,
                                            @NotNull List<DialogBody> body,
                                            @NotNull List<? extends @Nullable DialogInput> inputs) {
        DialogBase.Builder base = DialogBase.builder(title)
                .canCloseWithEscape(canCloseWithEscape)
                .pause(true)
                .afterAction(DialogBase.DialogAfterAction.CLOSE);
        if (!body.isEmpty()) {
            base.body(body);
        }
        List<DialogInput> builtInputs = present(inputs);
        if (!builtInputs.isEmpty()) {
            base.inputs(builtInputs);
        }
        return base.build();
    }

    private static <T> @NotNull List<T> present(@NotNull List<? extends @Nullable T> items) {
        List<T> present = new ArrayList<>(items.size());
        for (T item : items) {
            if (item != null) {
                present.add(item);
            }
        }
        return present;
    }
}
