package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu;

import io.papermc.paper.dialog.DialogResponseView;
import net.democracycraft.homelandSecurity.fixtures.DialogStyles;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** The button that needs a node its screen does not: one check, at build and on click. */
class MenuDialogsTest {

    private static final DialogResponseView RESPONSE = mock(DialogResponseView.class);

    @Test
    void aButtonTheViewerMayNotUseIsLeftOut() {
        Player viewer = mock(Player.class);

        MenuButton button = MenuDialogs.button(DialogStyles.style(), ButtonRole.ACTION, Component.text("Void"), null,
                viewer, _ -> false, (_, _) -> {});

        assertThat(button).isNull();
    }

    @Test
    void aClickFromAPlayerWhoMayNoLongerClosesTheDialogAndRunsNothing() {
        Player player = mock(Player.class);
        List<String> ran = new ArrayList<>();

        MenuDialogs.whilePermitted(_ -> false, (_, _) -> ran.add("void")).click(player, RESPONSE);

        assertThat(ran).isEmpty();
        verify(player).closeDialog();
    }

    @Test
    void aClickFromAPlayerWhoMayRunsTheHandler() {
        Player player = mock(Player.class);
        List<String> ran = new ArrayList<>();

        MenuDialogs.whilePermitted(_ -> true, (_, _) -> ran.add("void")).click(player, RESPONSE);

        assertThat(ran).containsExactly("void");
        verify(player, never()).closeDialog();
    }
}
