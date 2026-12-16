package com.minecraftcitiesnetwork.homelandsecurity.dialog;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.DialogStyles;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;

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
        HomelandSecurity plugin = Plugins.mock();
        Mockito.when(plugin.dialogStyle()).thenReturn(DialogStyles.style());
        return plugin;
    }

    private static DialogResponseView typed(@Nullable String reason) {
        DialogResponseView response = Mockito.mock(DialogResponseView.class);
        Mockito.when(response.getText("void_reason")).thenReturn(reason);
        return response;
    }

    @Test
    void aBlankReasonIsRefusedWithTheMissingReasonLineAndTheActionIsNotReached() {
        ConfirmScreen.Outcome outcome = new Voiding().confirm(Mockito.mock(Player.class), typed("   ")).join();

        Assertions.assertThat(outcome).isNotNull();
        Assertions.assertThat(outcome.landing()).isEqualTo(ConfirmScreen.Outcome.Landing.STAY);
        Assertions.assertThat(outcome.status().kind()).isEqualTo(StatusLine.Kind.ERROR);
        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(outcome.status().text()))
                .isEqualTo("A reason is required.");
        Assertions.assertThat(reasons).isEmpty();
    }

    @Test
    void aMissingReasonBoxIsRefusedToo() {
        ConfirmScreen.Outcome outcome = new Voiding().confirm(Mockito.mock(Player.class), typed(null)).join();

        Assertions.assertThat(outcome).isNotNull();
        Assertions.assertThat(outcome.landing()).isEqualTo(ConfirmScreen.Outcome.Landing.STAY);
        Assertions.assertThat(reasons).isEmpty();
    }

    @Test
    void aTypedReasonReachesTheActionTrimmed() {
        ConfirmScreen.Outcome outcome = new Voiding().confirm(Mockito.mock(Player.class), typed("  bug in the rule  ")).join();

        Assertions.assertThat(reasons).containsExactly("bug in the rule");
        Assertions.assertThat(outcome).isNotNull();
        Assertions.assertThat(outcome.landing()).isNotEqualTo(ConfirmScreen.Outcome.Landing.STAY);
    }

    @Test
    void theScreenIsAnIrreversibleConfirmationTitledFromItsText() {
        Voiding screen = new Voiding();

        Assertions.assertThat(screen.isConfirmation()).isTrue();
        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(screen.subject())).isEqualTo("Void");
    }
}
