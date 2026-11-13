package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.duel;

import net.democracycraft.homelandSecurity.internal.gameplay.duel.DuelActions;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * The text of the screen a challenged player is shown.
 * <p>
 * Screen-wide placeholders: {@code %challenger_name%}, {@code %duration%} (how long a duel lasts)
 * and {@code %expires_in%} (how long the challenge had left when the screen opened). The status
 * lines also bind {@code %player_name%}.
 */
public class IncomingDuelMenuConfig extends ScreenText<IncomingDuelMenuSettings> {

    public IncomingDuelMenuConfig(@NotNull IncomingDuelMenuSettings settings, @NotNull Map<String, String> placeholders) {
        super(settings, placeholders);
    }

    /** The status line for a challenge that could not be accepted. */
    public @NotNull Component refusedStatus(@NotNull DuelActions.Refused refused) {
        IncomingDuelMenuSettings settings = settings();
        String template = switch (refused.reason()) {
            case OFFLINE -> settings.offlineStatus();
            // Nobody can challenge themselves, so the no-challenge line stands in for it.
            case NO_CHALLENGE, SELF -> settings.noChallengeStatus();
            case ALREADY_DUELLING -> settings.alreadyDuellingStatus();
            case IN_COMBAT -> settings.inCombatStatus();
            case OTHER_DUELLING -> settings.challengerDuellingStatus();
            case OTHER_IN_COMBAT -> settings.challengerInCombatStatus();
        };
        return text(template, Map.of("%player_name%", refused.playerName()));
    }
}
