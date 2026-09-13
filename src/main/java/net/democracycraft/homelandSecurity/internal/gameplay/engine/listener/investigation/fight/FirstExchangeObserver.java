package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Told when two players first come to blows in a fight - the hit or shot that opens their exchange.
 * <p>
 * {@link FightRouting} decides that moment; what gets said about it lives behind this, so routing
 * stays a pure router and attacks can be routed in a test with no server to talk to.
 */
@FunctionalInterface
public interface FirstExchangeObserver {

    /** Hears nothing: for routing attacks where nobody is to be told. */
    FirstExchangeObserver NONE = (_, _, _, _) -> {
    };

    /**
     * @param opening the attack that opened the exchange, already filed as the fight's last attack
     * @param fight   the fight it was filed into
     */
    void onFirstExchange(@NotNull UUID attackerId, @NotNull UUID victimId, @NotNull AttackDto opening, @NotNull FightDto fight);
}
