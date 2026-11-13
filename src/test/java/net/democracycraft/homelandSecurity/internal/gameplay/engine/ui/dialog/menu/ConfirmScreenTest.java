package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.fixtures.DialogStyles;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Pending;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A confirmation on top of a list, on top of a board. Each test confirms and checks where the
 * player lands, and with what line.
 */
class ConfirmScreenTest {

    private static final StatusLine REMOVED = StatusLine.ok(Component.text("Removed."));
    private static final DialogResponseView RESPONSE = mock(DialogResponseView.class);

    private final HomelandSecurity plugin = mock(HomelandSecurity.class);
    private final List<String> shown = new ArrayList<>();
    private final List<@Nullable StatusLine> statuses = new ArrayList<>();
    private final ListOfThings list = new ListOfThings();
    private Player player;

    @BeforeEach
    void setUp() {
        Server server = mock(Server.class);
        when(server.isPrimaryThread()).thenReturn(true);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getComponentLogger()).thenReturn(mock(ComponentLogger.class));
        when(plugin.getDialogStyle()).thenReturn(DialogStyles.style());
        player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.isOnline()).thenReturn(true);
        when(player.getName()).thenReturn("Steve");
        MenuNavigator.openRoot(player, new Board());
        MenuNavigator.open(player, list);
        shown.clear();
        statuses.clear();
    }

    @AfterEach
    void forget() {
        MenuNavigator.forget(player);
    }

    @Test
    void aDoneOutcomeLandsOnTheScreenUnderWithItsLine() {
        confirm(_ -> ConfirmScreen.Outcome.done(REMOVED).now());

        assertThat(shown).containsExactly("List");
        assertThat(statuses).containsExactly(REMOVED);
    }

    @Test
    void anOutcomeOntoATargetCutsTheTrailToIt() {
        confirm(_ -> ConfirmScreen.Outcome.onto(REMOVED, Board.class::isInstance).now());

        assertThat(shown).containsExactly("Board");
        assertThat(statuses).containsExactly(REMOVED);
    }

    @Test
    void anOutcomeOntoAnAbsentTargetOpensTheStandIn() {
        confirm(_ -> ConfirmScreen.Outcome.onto(REMOVED, Missing.class::isInstance,
                () -> Pending.now(new Screen("Stand-in"))).now());

        assertThat(shown).containsExactly("Stand-in");
        assertThat(statuses).containsExactly(REMOVED);
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void aStandInThatLoadsIsBuiltFromWhatLoaded() {
        confirm(_ -> ConfirmScreen.Outcome.onto(REMOVED, Missing.class::isInstance,
                () -> new Pending<>(CompletableFuture.completedFuture("Loaded board"),
                        name -> Opening.screen(new Screen(name)))).now());

        assertThat(shown).containsExactly("Loaded board");
        assertThat(statuses).containsExactly(REMOVED);
    }

    @Test
    void anOutcomeOntoATargetOnTheTrailIgnoresTheStandIn() {
        confirm(_ -> ConfirmScreen.Outcome.onto(REMOVED, Board.class::isInstance,
                () -> Pending.now(new Screen("Stand-in"))).now());

        assertThat(shown).containsExactly("Board");
    }

    @Test
    void aNextOutcomeDropsTheConfirmationAndOpensTheNextScreenOnTop() {
        confirm(_ -> ConfirmScreen.Outcome.next(REMOVED, () -> Pending.now(new Screen("Case"))).now());

        assertThat(shown).containsExactly("Case");
        assertThat(statuses).containsExactly(REMOVED);
        assertThat(MenuNavigator.backLabel(player, Component.text("Close"), Component.text("Back to ")))
                .isEqualTo(Component.text("Back to ").append(Component.text("List")));
    }

    @Test
    void aNextScreenThatIsRefusedShowsOnTheScreenUnderTheConfirmation() {
        StatusLine taken = StatusLine.error(Component.text("Taken."));
        confirm(_ -> ConfirmScreen.Outcome.next(REMOVED, () -> new Pending<>(CompletableFuture.completedFuture(0),
                _ -> Opening.refused(taken))).now());

        assertThat(shown).containsExactly("List");
        assertThat(statuses).containsExactly(taken);
    }

    @Test
    void mainThreadRunsOnTheMainThreadOnlyWhileThePlayerIsOnline() {
        Confirm confirm = new Confirm(_ -> CompletableFuture.completedFuture(null));
        List<String> ran = new ArrayList<>();

        confirm.mainThread(player).execute(() -> ran.add("online"));
        when(player.isOnline()).thenReturn(false);
        confirm.mainThread(player).execute(() -> ran.add("offline"));

        assertThat(ran).containsExactly("online");
    }

    @Test
    void aRefusedOutcomeShowsTheConfirmationAgain() {
        StatusLine needReason = StatusLine.error(Component.text("Give a reason."));
        confirm(_ -> ConfirmScreen.Outcome.refused(needReason).now());

        assertThat(shown).containsExactly("Confirm");
        assertThat(statuses).containsExactly(needReason);
    }

    @Test
    void aFailedActionLandsUnderWithTheStylesFailureLine() {
        confirm(_ -> CompletableFuture.failedFuture(new IllegalStateException("database down")));

        assertThat(shown).containsExactly("List");
        assertThat(statuses.getFirst().success()).isFalse();
        assertThat(statuses.getFirst().text()).isEqualTo(DialogStyles.style().actionFailedStatus());
    }

    @Test
    void anActionThatThrowsIsAFailureToo() {
        confirm(_ -> {
            throw new IllegalStateException("bug");
        });

        assertThat(shown).containsExactly("List");
        assertThat(statuses.getFirst().success()).isFalse();
    }

    @Test
    void aNullOutcomeLeavesThePlayerWhereTheActionPutThem() {
        confirm(_ -> CompletableFuture.completedFuture(null));

        assertThat(shown).isEmpty();
    }

    @Test
    void aPlayerNoLongerPermittedHasTheDialogClosedAndNothingRuns() {
        List<String> ran = new ArrayList<>();
        Confirm confirm = new Confirm(_ -> {
            ran.add("act");
            return CompletableFuture.completedFuture(ConfirmScreen.Outcome.done(REMOVED));
        });
        MenuNavigator.open(player, confirm);
        shown.clear();
        confirm.permitted = false;

        MenuDialogs.whilePermitted(confirm::permitted, confirm::confirm).click(player, RESPONSE);

        assertThat(ran).isEmpty();
        verify(player).closeDialog();
        assertThat(shown).isEmpty();
    }

    @Test
    void aPermittedPlayersClickRuns() {
        List<String> ran = new ArrayList<>();

        MenuDialogs.whilePermitted(list::permitted, (_, _) -> ran.add("row")).click(player, RESPONSE);

        assertThat(ran).containsExactly("row");
        verify(player, never()).closeDialog();
    }

    @Test
    void anActionOnAPlainScreenThatIsRefusedShowsThatScreenAgain() {
        StatusLine lookAtABlock = StatusLine.error(Component.text("Look at a block."));

        MenuNavigator.act(plugin, player, list, () -> ConfirmScreen.Outcome.refused(lookAtABlock).now());

        assertThat(shown).containsExactly("List");
        assertThat(statuses).containsExactly(lookAtABlock);
    }

    @Test
    void anActionOnAPlainScreenThatFailsShowsThatScreenWithTheStylesFailureLine() {
        MenuNavigator.act(plugin, player, list, () -> {
            throw new IllegalStateException("treasury down");
        });

        assertThat(shown).containsExactly("List");
        assertThat(statuses.getFirst().text()).isEqualTo(DialogStyles.style().actionFailedStatus());
    }

    @Test
    void anActionOnAPlainScreenLandsWhereItsOutcomeSays() {
        MenuNavigator.act(plugin, player, list, () -> ConfirmScreen.Outcome.onto(REMOVED, Board.class::isInstance).now());

        assertThat(shown).containsExactly("Board");
        assertThat(statuses).containsExactly(REMOVED);
    }

    @Test
    void aRefusalOnAConfirmationOpenedAsARootShowsItAgainUnderTheLine() {
        StatusLine taken = StatusLine.error(Component.text("Somebody else has claimed this case."));
        // A body's claim: the confirmation opened straight as a root.
        Confirm confirm = confirmAsRoot(confirming -> MenuNavigator.openRoot(player, confirming),
                _ -> ConfirmScreen.Outcome.done(taken).now());

        assertThat(shown).containsExactly("Confirm");
        assertThat(statuses).containsExactly(taken);
        assertThat(confirm.reopened).isEqualTo(1);
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
        verify(player, never()).closeDialog();
    }

    @Test
    void aRefusalOnAConfirmationShownAsARootShowsItAgainUnderTheLine() {
        StatusLine taken = StatusLine.error(Component.text("Somebody else has claimed this case."));
        // /hs investigation open: the confirmation shown through the navigator as a root.
        confirmAsRoot(confirming -> MenuNavigator.show(plugin, player, MenuNavigator.Placement.ROOT,
                Pending.now(confirming)), _ -> ConfirmScreen.Outcome.done(taken).now());

        assertThat(shown).containsExactly("Confirm");
        assertThat(statuses).containsExactly(taken);
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
        verify(player, never()).closeDialog();
    }

    @Test
    void aFailureOnARootConfirmationShowsItAgainWithTheStylesFailureLine() {
        confirmAsRoot(confirming -> MenuNavigator.openRoot(player, confirming),
                _ -> CompletableFuture.failedFuture(new IllegalStateException("database down")));

        assertThat(shown).containsExactly("Confirm");
        assertThat(statuses.getFirst().text()).isEqualTo(DialogStyles.style().actionFailedStatus());
        verify(player, never()).closeDialog();
    }

    @Test
    void aRootConfirmationThePlayerMayNoLongerSeeClosesInstead() {
        Confirm confirm = confirmAsRoot(confirming -> MenuNavigator.openRoot(player, confirming), _ -> {
            throw new IllegalStateException("database down");
        }, false);

        confirm.permitted = false;
        confirm.confirm(player, RESPONSE);

        assertThat(shown).isEmpty();
        verify(player).closeDialog();
    }

    @Test
    void itIsAConfirmation() {
        assertThat(new Confirm(_ -> CompletableFuture.completedFuture(null)).isConfirmation()).isTrue();
        verify(player, never()).closeDialog();
    }

    private void confirm(@NotNull Function<Player, CompletableFuture<ConfirmScreen.Outcome>> action) {
        Confirm confirm = new Confirm(action);
        MenuNavigator.open(player, confirm);
        shown.clear();
        statuses.clear();
        confirm.confirm(player, RESPONSE);
    }

    /** Opens a confirmation as the start of a fresh trail with {@code open}, then confirms it. */
    private @NotNull Confirm confirmAsRoot(@NotNull Consumer<Confirm> open,
                                           @NotNull Function<Player, CompletableFuture<ConfirmScreen.Outcome>> action) {
        return confirmAsRoot(open, action, true);
    }

    private @NotNull Confirm confirmAsRoot(@NotNull Consumer<Confirm> open,
                                           @NotNull Function<Player, CompletableFuture<ConfirmScreen.Outcome>> action,
                                           boolean click) {
        Confirm confirm = new Confirm(action);
        open.accept(confirm);
        shown.clear();
        statuses.clear();
        if (click) {
            confirm.confirm(player, RESPONSE);
        }
        return confirm;
    }

    private class Screen implements NavigableMenu {

        private final String name;

        Screen(String name) {
            this.name = name;
        }

        @Override
        public @NotNull NavigableMenu reopen() {
            return this;
        }

        @Override
        public @NotNull Component subject() {
            return Component.text(name);
        }

        @Override
        public void showTo(@NotNull Player viewer, @Nullable StatusLine status) {
            shown.add(name);
            statuses.add(status);
        }

        @Override
        public @NotNull Dialog render(@Nullable StatusLine status) {
            throw new UnsupportedOperationException();
        }
    }

    private final class Board extends Screen {
        Board() {
            super("Board");
        }
    }

    private final class Missing extends Screen {
        Missing() {
            super("Missing");
        }
    }

    private final class ListOfThings extends Screen {
        ListOfThings() {
            super("List");
        }
    }

    private record Titles(String titleArea, String titleSubject) implements ScreenSettings {
    }

    private final class Confirm extends ConfirmScreen {

        private final Function<Player, CompletableFuture<Outcome>> action;
        boolean permitted = true;
        int reopened;

        Confirm(Function<Player, CompletableFuture<Outcome>> action) {
            super(ConfirmScreenTest.this.plugin);
            this.action = action;
        }

        @Override
        protected @NotNull ScreenText<?> text() {
            return new ScreenText<>(new Titles("ADMIN", "Confirm"), Map.of());
        }

        @Override
        protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
            return List.of();
        }

        @Override
        protected @NotNull ButtonRole role() {
            return ButtonRole.IRREVERSIBLE;
        }

        @Override
        protected @NotNull Component confirmLabel() {
            return Component.text("Remove");
        }

        @Override
        protected @NotNull CompletableFuture<@Nullable Outcome> act(@NotNull Player player,
                                                                   @NotNull DialogResponseView response) {
            return action.apply(player);
        }

        @Override
        public boolean permitted(@NotNull Player player) {
            return permitted;
        }

        @Override
        public @NotNull NavigableMenu reopen() {
            reopened++;
            return this;
        }

        @Override
        public void showTo(@NotNull Player viewer, @Nullable StatusLine status) {
            shown.add("Confirm");
            statuses.add(status);
        }
    }
}
