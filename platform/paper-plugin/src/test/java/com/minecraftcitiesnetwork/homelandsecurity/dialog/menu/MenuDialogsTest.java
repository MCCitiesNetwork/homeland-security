package com.minecraftcitiesnetwork.homelandsecurity.dialog.menu;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.DialogStyles;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;


/**
 * The button that needs a node its screen does not: one check, at build and on click. And what a screen
 * leaves out - a {@link MenuButton#none()}, a {@link MenuDialogs#noLine()}, a {@link MenuDialogs#noInput()} and
 * {@link StatusLine#none()} - which is dropped in one place, so it is never drawn, clicked or counted.
 */
class MenuDialogsTest {

    private static final DialogResponseView RESPONSE = Mockito.mock(DialogResponseView.class);

    @Test
    void aButtonTheViewerMayNotUseIsLeftOut() {
        Player viewer = Mockito.mock(Player.class);

        MenuButton button = MenuDialogs.button(DialogStyles.style(), ButtonRole.ACTION, Component.text("Void"), null,
                viewer, _ -> false, (_, _) -> {});

        Assertions.assertThat(button).isSameAs(MenuButton.none());
    }

    @Test
    void aClickFromAPlayerWhoMayNoLongerClosesTheDialogAndRunsNothing() {
        Player player = Mockito.mock(Player.class);
        List<String> ran = new ArrayList<>();

        MenuDialogs.whilePermitted(_ -> false, (_, _) -> ran.add("void")).click(player, RESPONSE);

        Assertions.assertThat(ran).isEmpty();
        Mockito.verify(player).closeDialog();
    }

    @Test
    void aClickFromAPlayerWhoMayRunsTheHandler() {
        Player player = Mockito.mock(Player.class);
        List<String> ran = new ArrayList<>();

        MenuDialogs.whilePermitted(_ -> true, (_, _) -> ran.add("void")).click(player, RESPONSE);

        Assertions.assertThat(ran).containsExactly("void");
        Mockito.verify(player, Mockito.never()).closeDialog();
    }

    @Test
    void noneIsAButtonThatHoldsNothingToDrawOrClick() {
        Assertions.assertThat(MenuButton.class.getPermittedSubclasses())
                .as("a button is a drawn button or none, and nothing else")
                .containsExactlyInAnyOrder(LiveButton.class, NoButton.class);
        List<Field> held = Arrays.stream(NoButton.class.getDeclaredFields())
                .filter(field -> !Modifier.isStatic(field.getModifiers()) && !field.isSynthetic())
                .toList();
        Assertions.assertThat(held).as("none holds no label, width or handler").isEmpty();
        Assertions.assertThat(MenuButton.none()).isSameAs(MenuButton.none()).isNotInstanceOf(LiveButton.class);
    }

    @Test
    void aNoneButtonIsLeftOutSoItIsNeitherClickedNorCounted() {
        LiveButton first = live();
        LiveButton second = live();

        Assertions.assertThat(MenuDialogs.live(List.of(first, MenuButton.none(), second, MenuButton.none())))
                .containsExactly(first, second);
        Assertions.assertThat(MenuDialogs.live(List.of(MenuButton.none()))).as("a screen of nones is a notice").isEmpty();
    }

    @Test
    void aLineOrInputThatIsLeftOutIsDropped() {
        String none = "left out";

        Assertions.assertThat(MenuDialogs.present(List.of("first", none, "second", none), none))
                .containsExactly("first", "second");
    }

    @Test
    void aScreenShownWithNoStatusLineShowsNone() {
        Assertions.assertThat(MenuDialogs.fullBody(StatusLine.none(), DialogStyles.style(), List.of())).isEmpty();
    }

    @Test
    void noneIsAStatusLineWithNothingToShow() {
        Assertions.assertThat(StatusLine.none().isNone()).isTrue();
        Assertions.assertThat(StatusLine.none().kind()).isEqualTo(StatusLine.Kind.NONE);
        Assertions.assertThat(StatusLine.ok(Component.text("Saved.")).isNone()).isFalse();
        Assertions.assertThat(StatusLine.error(Component.text("Refused.")).isNone()).isFalse();
        Assertions.assertThatThrownBy(() -> StatusLine.none().component(DialogStyles.style()))
                .isInstanceOf(IllegalStateException.class);
    }

    private static @NotNull LiveButton live() {
        return new LiveButton(Mockito.mock(ActionButton.Builder.class), (_, _) -> {});
    }
}
