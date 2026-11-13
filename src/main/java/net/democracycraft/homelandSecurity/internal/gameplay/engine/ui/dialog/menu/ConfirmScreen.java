package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Pending;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * A screen that only asks the player to confirm one action: the subclass's details, one action
 * button, and Cancel in the exit slot.
 * <p>
 * The subclass gives the text and the {@link #act action}. The button is gated by
 * {@link #permitted}, like every screen's, and runs the action through {@link MenuNavigator#act},
 * which lands where the {@link Outcome} says. A viewer who {@link #canAct cannot act} is shown the
 * screen without the button, under the line {@link #whyNot} gives.
 */
public abstract class ConfirmScreen implements NavigableMenu {

    /**
     * Where an action lands: a confirmation's, or any button's run through {@link MenuNavigator#act}.
     *
     * @param status     the line shown at the top of the screen landed on
     * @param match      the screen to land on, the nearest on the trail that it accepts
     * @param ifAbsent   opened where {@code fallbackAt} says when no screen matches; {@code null} to
     *                   land on the screen under the confirmation instead
     * @param fallbackAt where {@code ifAbsent} opens
     * @param stay       true to show the screen acted from again, as for a refused reason box
     */
    public record Outcome(@NotNull StatusLine status,
                          @NotNull Predicate<? super NavigableMenu> match,
                          @Nullable Supplier<? extends Pending<?>> ifAbsent,
                          @NotNull MenuNavigator.Placement fallbackAt,
                          boolean stay) {

        /**
         * Lands on the screen under the confirmation. With nothing under it, as for a confirmation
         * opened as a root, the confirmation is shown again, rebuilt, under {@code status}.
         */
        public static @NotNull Outcome done(@NotNull StatusLine status) {
            return new Outcome(status, _ -> true, null, MenuNavigator.Placement.ROOT, false);
        }

        /**
         * Lands on the nearest screen on the trail that {@code match} accepts, or the screen under
         * the confirmation.
         *
         * @param match such as {@code CaseAdminMenu.class::isInstance}
         */
        public static @NotNull Outcome onto(@NotNull StatusLine status,
                                            @NotNull Predicate<? super NavigableMenu> match) {
            return new Outcome(status, match, null, MenuNavigator.Placement.ROOT, false);
        }

        /**
         * {@code line} in the success colour, on the nearest {@code screen} on the trail, or the screen
         * under the confirmation: {@link #onto(StatusLine, Predicate)} for the usual landing.
         *
         * @param screen such as {@code CaseAdminMenu.class}
         */
        public static @NotNull Outcome ok(@NotNull Component line, @NotNull Class<?> screen) {
            return onto(StatusLine.ok(line), screen::isInstance);
        }

        /** {@link #ok}, with {@code line} in the error colour: refused, or failed. */
        public static @NotNull Outcome error(@NotNull Component line, @NotNull Class<?> screen) {
            return onto(StatusLine.error(line), screen::isInstance);
        }

        /**
         * Lands on the nearest screen on the trail that {@code match} accepts, or opens
         * {@code ifAbsent} as the start of a new trail: the stand-in parent of a confirmation
         * opened by a command with nothing under it.
         */
        public static @NotNull Outcome onto(@NotNull StatusLine status,
                                            @NotNull Predicate<? super NavigableMenu> match,
                                            @NotNull Supplier<? extends Pending<?>> ifAbsent) {
            return new Outcome(status, match, ifAbsent, MenuNavigator.Placement.ROOT, false);
        }

        /**
         * Drops the confirmations and opens {@code next} on top of the screen under them, with
         * {@code status} at the top: an action that leads on to another screen, such as claiming a
         * case and then showing it. Back from there returns to the screen under the confirmation.
         * {@code next} is asked for on the main thread, so its load starts there.
         */
        public static @NotNull Outcome next(@NotNull StatusLine status,
                                            @NotNull Supplier<? extends Pending<?>> next) {
            return new Outcome(status, _ -> false, next, MenuNavigator.Placement.ON_TOP, false);
        }

        /** Shows the screen acted from again with {@code status}, having done nothing. */
        public static @NotNull Outcome refused(@NotNull StatusLine status) {
            return new Outcome(status, _ -> true, null, MenuNavigator.Placement.ROOT, true);
        }

        /** This outcome as {@link #act}'s result, for an action decided without waiting. */
        public @NotNull CompletableFuture<@Nullable Outcome> now() {
            return CompletableFuture.completedFuture(this);
        }
    }

    protected final @NotNull HomelandSecurity plugin;

    /** @param plugin the plugin: the dialog style, read each time the screen renders, and the main-thread hop */
    protected ConfirmScreen(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    /** The screen's text, whose title gives the default {@link #area()} and {@link #subject()}. */
    protected abstract @NotNull ScreenText<?> text();

    /** The area part of the title: the text's area by default. The subject part is {@link #subject()}. */
    protected @NotNull Component area() {
        return text().area();
    }

    @Override
    public @NotNull Component subject() {
        return text().title();
    }

    /** What the action will do, below the status line. {@code null} entries are left out. */
    protected abstract @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style);

    /** {@link ButtonRole#IRREVERSIBLE} for an action that cannot be undone, else {@link ButtonRole#ACTION}. */
    protected abstract @NotNull ButtonRole role();

    /** The action button's label. */
    protected abstract @NotNull Component confirmLabel();

    /**
     * Carries out the action, on the main thread. The future may complete on any thread, so build
     * only text in it; it is landed on the main thread. A check that finds the action no longer
     * applies (the case has gone, nothing is owed) returns an {@link Outcome} saying so, like any
     * other result; a lost permission is {@link #permitted}'s, asked before this runs. Complete with
     * {@code null} only when the action has put the player in the world, such as one that closes the
     * dialog and teleports them: {@code act} never navigates itself. An exception, thrown or completed with, is logged
     * and lands with the style's {@link DialogStyle#actionFailedStatus()}.
     *
     * @param response what the inputs from {@link #inputs} held
     */
    protected abstract @NotNull CompletableFuture<@Nullable Outcome> act(
            @NotNull Player player, @NotNull DialogResponseView response);

    /**
     * Whether {@code viewer} can still carry the action out, asked each time the screen is built.
     * False leaves the action button out, so the screen never offers a click that could only be
     * refused, such as Claim on a case somebody else has claimed, and offers only its exit under the
     * line saying why. True by default. The action checks again on the click, as every handler does.
     */
    protected boolean canAct(@NotNull Player viewer) {
        return true;
    }

    /**
     * Why {@link #canAct} is false for {@code viewer}: the red line the screen shows in place of the
     * button, so a screen first drawn without it still says why. Asked only when {@code canAct} is
     * false. {@code null}, the default, for none. Give the same text the action's refusal would, so the
     * screen shown again after one says it once.
     */
    protected @Nullable Component whyNot(@NotNull Player viewer) {
        return null;
    }

    /** The inputs above the button, such as a reason box. None by default. */
    protected @NotNull List<? extends @Nullable DialogInput> inputs(@NotNull DialogStyle style) {
        return List.of();
    }

    /**
     * Runs a task on the main thread while {@code player} is online, for an {@link #act} that goes on
     * from a result off it: {@code save.thenApplyAsync(saved -> ..., mainThread(player))}. A task for
     * a player who has gone offline is dropped, so nothing lands.
     */
    protected final @NotNull Executor mainThread(@NotNull Player player) {
        return task -> MenuNavigator.onMain(plugin, player, task);
    }

    /**
     * The exit: Cancel. Override only for a Cancel that truly reads otherwise.
     *
     * @param offered whether the screen offers its action button
     */
    protected @NotNull MenuButton exit(@NotNull DialogStyle style, boolean offered) {
        return MenuDialogs.cancelExit(style);
    }

    @Override
    public final boolean isConfirmation() {
        return true;
    }

    /** Draws the screen for {@code viewer}: the action button only while they {@link #canAct can act}. */
    @Override
    public void showTo(@NotNull Player viewer, @Nullable StatusLine status) {
        viewer.showDialog(render(viewer, status));
    }

    /**
     * This screen's dialog for nobody in particular, with the action button offered. The navigator
     * shows a confirmation through {@link #showTo}, which draws it for its viewer; the click is
     * checked either way.
     */
    @Override
    public final @NotNull Dialog render(@Nullable StatusLine status) {
        return draw(true, null, status);
    }

    /**
     * This screen's dialog for {@code viewer}, with {@code status} first. Without the action button,
     * the reason {@link #whyNot} gives follows {@code status}, unless {@code status} already says it.
     */
    public final @NotNull Dialog render(@NotNull Player viewer, @Nullable StatusLine status) {
        boolean offered = canAct(viewer);
        return draw(offered, offered ? null : whyNot(viewer), status);
    }

    /**
     * @param offered whether to draw the action button
     * @param why     the red line in the button's place, or {@code null} for none
     */
    private @NotNull Dialog draw(boolean offered, @Nullable Component why, @Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        List<DialogBody> body = new ArrayList<>();
        if (why != null && (status == null || !status.text().equals(why))) {
            body.add(StatusLine.error(why).body(current));
        }
        for (DialogBody detail : details(current)) {
            if (detail != null) {
                body.add(detail);
            }
        }
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, area(), subject()),
                status,
                body,
                inputs(current),
                offered ? List.of(MenuDialogs.button(current, role(), confirmLabel(), null, this::confirm)) : List.of(),
                exit(current, offered));
    }

    /** The action button's handler, run once {@link #permitted} has let it through. */
    final void confirm(@NotNull Player player, @NotNull DialogResponseView response) {
        MenuNavigator.act(plugin, player, this, () -> act(player, response));
    }
}
