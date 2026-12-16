package com.minecraftcitiesnetwork.homelandsecurity.dialog.menu;

import org.assertj.core.api.Assertions;

import io.papermc.paper.dialog.DialogResponseView;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback;
import java.lang.ref.WeakReference;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.audience.Audience;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * A dialog's buttons reach their handlers through one {@link ClickHandlers}, and the first click lets
 * go of all of them. Each callback is invoked here the way Paper invokes it.
 */
class ClickHandlersTest {

    private static final DialogResponseView RESPONSE = (DialogResponseView) Proxy.newProxyInstance(
            ClickHandlersTest.class.getClassLoader(),
            new Class<?>[]{DialogResponseView.class},
            (_, _, _) -> null);

    private final Player clicker = Mockito.mock(Player.class);

    @Test
    void aClickRunsItsOwnHandlerWithWhoClickedAndWhatTheyEntered() {
        ClickHandlers handlers = new ClickHandlers(Loggers.quiet("ClickHandlersTest"));
        List<String> ran = new ArrayList<>();
        List<Object> seen = new ArrayList<>();
        handlers.callbackFor((_, _) -> ran.add("first"));
        DialogActionCallback second = handlers.callbackFor((player, response) -> {
            ran.add("second");
            seen.add(player);
            seen.add(response);
        });

        second.accept(RESPONSE, clicker);

        Assertions.assertThat(ran).containsExactly("second");
        Assertions.assertThat(seen).hasSize(2);
        Assertions.assertThat(seen.get(0)).isSameAs(clicker);
        Assertions.assertThat(seen.get(1)).isSameAs(RESPONSE);
    }

    @Test
    void aClickFromSomethingThatIsNotAPlayerIsDroppedAndReleasesNothing() {
        ClickHandlers handlers = new ClickHandlers(Loggers.quiet("ClickHandlersTest"));
        List<String> ran = new ArrayList<>();
        DialogActionCallback only = handlers.callbackFor((_, _) -> ran.add("only"));

        only.accept(RESPONSE, Audience.empty());

        Assertions.assertThat(ran).isEmpty();
        Assertions.assertThat(handlers.released()).isFalse();

        only.accept(RESPONSE, clicker);
        Assertions.assertThat(ran).containsExactly("only");
    }

    @Test
    void theFirstClickReleasesEveryHandlerAndALaterClickDoesNothing() {
        ClickHandlers handlers = new ClickHandlers(Loggers.quiet("ClickHandlersTest"));
        List<String> ran = new ArrayList<>();
        DialogActionCallback first = handlers.callbackFor((_, _) -> ran.add("first"));
        DialogActionCallback second = handlers.callbackFor((_, _) -> ran.add("second"));

        first.accept(RESPONSE, clicker);
        second.accept(RESPONSE, clicker);
        first.accept(RESPONSE, clicker);

        Assertions.assertThat(ran).containsExactly("first");
        Assertions.assertThat(handlers.released()).isTrue();
    }

    @Test
    void aHandlerThatThrowsStillReleasesTheRest() {
        ClickHandlers handlers = new ClickHandlers(Loggers.quiet("ClickHandlersTest"));
        List<String> ran = new ArrayList<>();
        DialogActionCallback failing = handlers.callbackFor((_, _) -> {
            throw new IllegalStateException("boom");
        });
        DialogActionCallback other = handlers.callbackFor((_, _) -> ran.add("other"));

        failing.accept(RESPONSE, clicker);
        other.accept(RESPONSE, clicker);

        Assertions.assertThat(ran).isEmpty();
        Assertions.assertThat(handlers.released()).isTrue();
    }

    @Test
    void whatAnUnclickedSiblingCapturedCanBeCollectedWhileItsCallbackLives() throws InterruptedException {
        ClickHandlers handlers = new ClickHandlers(Loggers.quiet("ClickHandlersTest"));
        DialogActionCallback clicked = handlers.callbackFor((_, _) -> { });
        WeakReference<Object> menu = siblingCapturing(handlers);
        // Held the way Adventure holds it: the callback outlives the click.
        DialogActionCallback sibling = lastSibling;

        clicked.accept(RESPONSE, clicker);

        for (int attempt = 0; attempt < 50 && menu.get() != null; attempt++) {
            System.gc();
            Thread.sleep(10);
        }
        Assertions.assertThat(menu.get()).as("the menu a sibling's handler captured").isNull();
        Assertions.assertThat(sibling).isNotNull();
    }

    private DialogActionCallback lastSibling;

    /** Registers a handler that captures a large object standing in for its menu. */
    private WeakReference<Object> siblingCapturing(ClickHandlers handlers) {
        Object menu = new byte[1 << 20];
        ClickHandler handler = (_, _) -> menu.hashCode();
        lastSibling = handlers.callbackFor(handler);
        return new WeakReference<>(menu);
    }
}
