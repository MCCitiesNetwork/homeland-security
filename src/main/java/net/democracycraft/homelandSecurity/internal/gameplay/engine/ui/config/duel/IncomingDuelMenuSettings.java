package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.duel;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/incoming-duel-menu.yml}, as Configurate reads
 * them. {@link IncomingDuelMenuConfig} is the screen's text, read from this; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record IncomingDuelMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("challenged-minimessage") String challengedMiniMessage,
        @Setting("info-minimessage") String infoMiniMessage,
        @Setting("expiry-minimessage") String expiryMiniMessage,
        @Setting("accept-label") String acceptLabel,
        @Setting("decline-label") String declineLabel,
        @Setting("offline-status") String offlineStatus,
        @Setting("no-challenge-status") String noChallengeStatus,
        @Setting("already-duelling-status") String alreadyDuellingStatus,
        @Setting("in-combat-status") String inCombatStatus,
        @Setting("challenger-duelling-status") String challengerDuellingStatus,
        @Setting("challenger-in-combat-status") String challengerInCombatStatus
) implements ScreenSettings {
}
