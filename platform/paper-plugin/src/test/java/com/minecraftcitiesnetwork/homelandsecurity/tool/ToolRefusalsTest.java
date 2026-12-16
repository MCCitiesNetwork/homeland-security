package com.minecraftcitiesnetwork.homelandsecurity.tool;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A refusal is sent once in a short while to one player, however many events a held click fires.
 */
class ToolRefusalsTest {

    @Test
    @DisplayName("a player is told once, again after the window, and each player has their own window")
    void toldOnceInAWhile() {
        AtomicLong clock = new AtomicLong(1_000_000L);
        ToolRefusals refusals = new ToolRefusals(clock::get);
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();

        Assertions.assertThat(refusals.mayTell(alice)).isTrue();
        clock.addAndGet(ToolRefusals.WINDOW_MILLIS - 1);
        Assertions.assertThat(refusals.mayTell(alice)).isFalse();
        Assertions.assertThat(refusals.mayTell(bob)).isTrue();
        clock.addAndGet(1);
        Assertions.assertThat(refusals.mayTell(alice)).isTrue();
    }

    @Test
    @DisplayName("a player who quit is told at once on their next refusal")
    void forgetLetsTheNextRefusalThrough() {
        AtomicLong clock = new AtomicLong(1_000_000L);
        ToolRefusals refusals = new ToolRefusals(clock::get);
        UUID alice = UUID.randomUUID();

        Assertions.assertThat(refusals.mayTell(alice)).isTrue();
        refusals.forget(alice);
        Assertions.assertThat(refusals.mayTell(alice)).isTrue();
    }
}
