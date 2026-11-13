package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/player-file-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record PlayerFileMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("wanted-minimessage") String wantedMiniMessage,
        @Setting("jail-serving-minimessage") String jailServingMiniMessage,
        @Setting("jail-fugitive-minimessage") String jailFugitiveMiniMessage,
        @Setting("jail-free-minimessage") String jailFreeMiniMessage,
        @Setting("unpaid-debt-minimessage") String unpaidDebtMiniMessage,
        @Setting("cases-minimessage") String casesMiniMessage,
        @Setting("kills-total-minimessage") String killsTotalMiniMessage,
        @Setting("kills-victim-minimessage") String killsVictimMiniMessage,
        @Setting("cases-label") String casesLabel,
        @Setting("wanted-points-label") String wantedPointsLabel,
        @Setting("jail-history-label") String jailHistoryLabel,
        @Setting("debts-label") String debtsLabel,
        @Setting("file-charges-label") String fileChargesLabel,
        @Setting("send-to-jail-label") String sendToJailLabel,
        @Setting("track-label") String trackLabel,
        @Setting("stop-track-label") String stopTrackLabel,
        @Setting("clear-wanted-label") String clearWantedLabel,
        @Setting("forgive-label") String forgiveLabel,
        @Setting("adjust-sentence-label") String adjustSentenceLabel,
        @Setting("release-label") String releaseLabel,
        @Setting("no-longer-applies-status") String noLongerAppliesStatus,
        @Setting("no-jails-status") String noJailsStatus
) implements ScreenSettings {
}
