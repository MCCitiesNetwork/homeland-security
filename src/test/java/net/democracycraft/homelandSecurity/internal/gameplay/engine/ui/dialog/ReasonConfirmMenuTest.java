package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.fixtures.DialogStyles;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ReasonSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A confirmation that asks why: a blank reason is refused before the action is reached, and a typed
 * one reaches it trimmed.
 */
class ReasonConfirmMenuTest {

    private record Settings(@NotNull String titleArea, @NotNull String titleSubject) implements ReasonSettings {

        @Override
        public @NotNull String reasonInputLabelMiniMessage() {
            return "Why?";
        }

        @Override
        public int reasonInputMaxLength() {
            return 64;
        }

        @Override
        public @NotNull String missingReasonMiniMessage() {
            return "A reason is required.";
        }

        @Override
        public @NotNull String confirmLabel() {
            return "Void";
        }
    }

    private final List<String> reasons = new ArrayList<>();

    private final class Voiding extends ReasonConfirmMenu<ScreenText<Settings>> {

        Voiding() {
            super(plugin(), new ScreenText<>(new Settings("CASE", "Void"), Map.of()));
        }

        CompletableFuture<@Nullable Outcome> confirm(Player player, DialogResponseView response) {
            return act(player, response);
        }

        @Override
        protected @NotNull CompletableFuture<@Nullable Outcome> actWithReason(
                @NotNull Player player, @NotNull String reason) {
            reasons.add(reason);
            return CompletableFuture.completedFuture(Outcome.done(StatusLine.ok(text.text("Voided."))));
        }

        @Override
        public @NotNull NavigableMenu reopen() {
            return new Voiding();
        }

        @Override
        protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
            return List.of();
        }
    }

    private static HomelandSecurity plugin() {
        HomelandSecurity plugin = mock(HomelandSecurity.class);
        when(plugin.getDialogStyle()).thenReturn(DialogStyles.style());
        return plugin;
    }

    private static DialogResponseView typed(@Nullable String reason) {
        DialogResponseView response = mock(DialogResponseView.class);
        when(response.getText("void_reason")).thenReturn(reason);
        return response;
    }

    @Test
    void aBlankReasonIsRefusedWithTheMissingReasonLineAndTheActionIsNotReached() {
        ConfirmScreen.Outcome outcome = new Voiding().confirm(mock(Player.class), typed("   ")).join();

        assertThat(outcome).isNotNull();
        assertThat(outcome.stay()).isTrue();
        assertThat(outcome.status().success()).isFalse();
        assertThat(PlainTextComponentSerializer.plainText().serialize(outcome.status().text()))
                .isEqualTo("A reason is required.");
        assertThat(reasons).isEmpty();
    }

    @Test
    void aMissingReasonBoxIsRefusedToo() {
        ConfirmScreen.Outcome outcome = new Voiding().confirm(mock(Player.class), typed(null)).join();

        assertThat(outcome).isNotNull();
        assertThat(outcome.stay()).isTrue();
        assertThat(reasons).isEmpty();
    }

    @Test
    void aTypedReasonReachesTheActionTrimmed() {
        ConfirmScreen.Outcome outcome = new Voiding().confirm(mock(Player.class), typed("  bug in the rule  ")).join();

        assertThat(reasons).containsExactly("bug in the rule");
        assertThat(outcome).isNotNull();
        assertThat(outcome.stay()).isFalse();
    }

    @Test
    void theScreenIsAnIrreversibleConfirmationTitledFromItsText() {
        Voiding screen = new Voiding();

        assertThat(screen.isConfirmation()).isTrue();
        assertThat(PlainTextComponentSerializer.plainText().serialize(screen.subject())).isEqualTo("Void");
    }
}
