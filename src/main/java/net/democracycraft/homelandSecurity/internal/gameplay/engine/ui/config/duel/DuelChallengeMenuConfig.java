package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.duel;

import net.democracycraft.homelandSecurity.internal.gameplay.duel.DuelActions;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * The text of the duel challenge form opened by {@code /duel}.
 * <p>
 * Screen-wide placeholders: {@code %duration%} (how long a duel lasts) and {@code %expiry%} (how
 * long a challenge waits for an answer). The status lines also bind {@code %player_name%}.
 */
public class DuelChallengeMenuConfig extends ScreenText<DuelChallengeMenuSettings> {

    public DuelChallengeMenuConfig(@NotNull DuelChallengeMenuSettings settings, @NotNull Map<String, String> placeholders) {
        super(settings, placeholders);
    }

    /** The status line for a challenge that was not sent. */
    public @NotNull Component refusedStatus(@NotNull DuelActions.Refused refused) {
        DuelChallengeMenuSettings settings = settings();
        String template = switch (refused.reason()) {
            // No challenge is asked for when sending one, so the offline line stands in for it.
            case OFFLINE, NO_CHALLENGE -> settings.offlineStatus();
            case SELF -> settings.selfStatus();
            case ALREADY_DUELLING -> settings.alreadyDuellingStatus();
            case IN_COMBAT -> settings.inCombatStatus();
            case OTHER_DUELLING -> settings.targetDuellingStatus();
            case OTHER_IN_COMBAT -> settings.targetInCombatStatus();
        };
        return text(template, Map.of("%player_name%", refused.playerName()));
    }
}
