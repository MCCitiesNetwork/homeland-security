package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.duel;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/duel-challenge-menu.yml}, as Configurate reads
 * them. {@link DuelChallengeMenuConfig} is the screen's text, read from this; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record DuelChallengeMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("info-minimessage") String infoMiniMessage,
        @Setting("rule-minimessage") String ruleMiniMessage,
        @Setting("current-duel-minimessage") String currentDuelMiniMessage,
        @Setting("name-label") String nameLabel,
        @Setting("send-label") String sendLabel,
        @Setting("sent-status") String sentStatus,
        @Setting("missing-name-status") String missingNameStatus,
        @Setting("offline-status") String offlineStatus,
        @Setting("self-status") String selfStatus,
        @Setting("already-duelling-status") String alreadyDuellingStatus,
        @Setting("in-combat-status") String inCombatStatus,
        @Setting("target-duelling-status") String targetDuellingStatus,
        @Setting("target-in-combat-status") String targetInCombatStatus
) implements ScreenSettings {
}
