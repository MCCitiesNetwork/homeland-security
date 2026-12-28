package com.minecraftcitiesnetwork.homelandsecurity.duel;

import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.CombatState;
import org.jetbrains.annotations.NotNull;

/**
 * What the duel screens and {@code /duel} share: the duel actions, built the same way for both.
 */
public final class DuelScreens {

    private DuelScreens() {
    }

    /** The duel actions, for the command and for the screens. */
    public static @NotNull DuelActions actions(@NotNull DuelHost plugin) {
        return new DuelActions(
                Visibility.of(plugin.plugin().getServer()),
                plugin::duelManager,
                id -> CombatState.isInCombat(plugin.fightManager(), plugin.fightLimits(), plugin.plugin().getServer(), id));
    }
}
