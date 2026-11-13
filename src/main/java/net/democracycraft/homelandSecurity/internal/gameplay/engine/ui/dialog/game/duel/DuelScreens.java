package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.duel;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.duel.DuelActions;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.CombatState;
import org.jetbrains.annotations.NotNull;

/**
 * What the duel screens and {@code /duel} share: the duel actions, built the same way for both.
 */
public final class DuelScreens {

    private DuelScreens() {
    }

    /** The duel actions, for the command and for the screens. */
    public static @NotNull DuelActions actions(@NotNull HomelandSecurity plugin) {
        return new DuelActions(
                plugin.getServer(),
                plugin::getDuelManager,
                id -> CombatState.isInCombat(plugin.getFightManager(), plugin.getServer(), id));
    }
}
