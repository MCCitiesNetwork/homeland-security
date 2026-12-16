package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import org.jetbrains.annotations.NotNull;

/**
 * Told when two players first come to blows in a fight - the hit or shot that opens their exchange.
 * <p>
 * {@link FightRouting} decides that moment; what gets said about it lives behind this, so routing
 * stays a pure router and attacks can be routed in a test with no server to talk to.
 */
@FunctionalInterface
public interface FirstExchangeObserver {

    /** Hears nothing: for routing attacks where nobody is to be told. */
    @NotNull FirstExchangeObserver NONE = (_, _) -> {
    };

    /**
     * @param opening the attack that opened the exchange, already filed as the fight's last attack. It
     *                says who answers on each side, which is who the exchange is between
     * @param fight   the fight it was filed into
     */
    void onFirstExchange(@NotNull AttackDto opening, @NotNull FightDto fight);

    /**
     * Every other blow between two players, filed as the fight's last attack: one of an exchange
     * already going. Nothing is said of most of them.
     *
     * @param blow  the attack, already filed
     * @param fight the fight it was filed into
     */
    default void onBlow(@NotNull AttackDto blow, @NotNull FightDto fight) {
    }
}
